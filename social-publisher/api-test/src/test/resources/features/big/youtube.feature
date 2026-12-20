Feature: a very large video to YouTube: resumable, one piece of chunk-mb per step, faults in the middle

  # Runs only with BIG_FILE (run.sh), e.g. FEATURES=classpath:features/big BIG_FILE=... api-test/run.sh postgres.
  # YouTube's limit is 256 GB or 12 hours (knowledgebase/curl/youtube.md), so any of the test files is within it.

  Background:
    * if (!testFiles.files || !testFiles.files.big) karate.abort()
    * def big = testFiles.files.big
    * def chunk = testFiles.chunk_mb * 1048576
    * def pieceCount = Math.ceil(big.size / chunk)
    * def mid = Math.floor(pieceCount / 2)
    * def C = call read('classpath:features/big/checks.js')
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * def accountId = connected.accountId
    * def fault = function(body) { karate.call('classpath:features/upload/fault.feature', { body: body }) }
    * def send =
      """
      function() {
        var r = karate.call('classpath:features/big/post.feature', { accountId: accountId, path: ['youtube', 'videos'],
          body: { video_url: big.url, snippet: { title: 'Big ' + big.name, categoryId: '22' }, status: { privacyStatus: 'private' } } });
        return karate.call('classpath:features/big/watch.feature', { accountId: accountId, uploadId: r.uploadId, platform: 'youtube', maxMinutes: 40 });
      }
      """
    * def mockSide = function(key) { return karate.call('classpath:features/big/received.feature', { key: key, platform: 'youtube' }) }

  Scenario: the whole file arrives in order, one piece per step, with progress while it moves
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * match w.upload.post_id == '#string'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, gaps: 0, overlap_bytes: 0, resends: 0 }
    * match m.received.bytes == big.size
    * match m.received.sha256 == big.sha256
    * def pieces = C.youtubePieces(m.calls)
    * match pieces == '#[pieceCount]'
    * match each pieces contains { askedFirst: true }
    * def wrong = pieces.filter(function(p) { return p.first != p.n * chunk || p.length != Math.min(chunk, big.size - p.first) })
    * match wrong == []
    * def statuses = pieces.map(function(p) { return p.status })
    * match statuses[pieceCount - 1] == 201
    * match each statuses.slice(0, pieceCount - 1) == 308
    * match C.of(m.calls, 'upload_start') == '#[1]'
    * match C.of(m.calls, 'upload_status') == '#[pieceCount]'
    * def p = C.progress(w.samples, big.size)
    * assert p.midSamples > 0
    * match p.decreases == 0
    * karate.log('YouTube', big.size, 'bytes in', pieceCount, 'pieces,', w.seconds, 's =', C.mb(big.size, w.seconds), 'MB/s')

  Scenario: a 5xx on a piece in the middle: retried after the delay, resumed from the byte YouTube has, the bytes still exact
    * fault({ platform: 'youtube', call: 'upload_piece', kind: 'fail', status: 503, message: 'backendError', nth: mid })
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, gaps: 0, overlap_bytes: 0 }
    * match m.received.bytes == big.size
    * match m.received.sha256 == big.sha256
    * def pieces = C.youtubePieces(m.calls)
    * match pieces == '#[pieceCount + 1]'
    * def failed = pieces[mid - 1]
    * def retry = pieces[mid]
    * match failed.status == 503
    * match retry.first == failed.first
    * assert retry.at - failed.at >= 900
    * match C.askedBefore(m.calls, retry.seq).fields.received == retry.first
    # the same resumable session all along, one video
    * match each pieces contains { id: '#(w.key)' }
    * match C.of(m.calls, 'upload_start') == '#[1]'

  Scenario: a 4xx on a piece in the middle fails at once with YouTube's message, nothing more is sent
    * fault({ platform: 'youtube', call: 'upload_piece', kind: 'fail', status: 400, message: 'mediaBodyRejected in the middle', nth: mid })
    * def w = send()
    * match w.upload.status == 'FAILED'
    * match w.upload.error.source == 'PLATFORM'
    * match w.upload.error.status == 400
    * match w.upload.error.detail contains 'mediaBodyRejected in the middle'
    * def m = mockSide(w.key)
    * def pieces = C.youtubePieces(m.calls)
    * match pieces == '#[mid]'
    * match m.received.complete == false
    * match m.received.bytes == (mid - 1) * chunk
    Given url mockUrl + '/mock/objects'
    When method get
    Then status 200
    And match response.youtube.videos == '#[0]'

  Scenario: the connection drops in the middle of a piece: the next step asks YouTube and resumes from its byte, not from the piece's start
    * fault({ platform: 'youtube', call: 'upload_piece', kind: 'drop', nth: mid })
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, gaps: 0, overlap_bytes: 0 }
    * match m.received.bytes == big.size
    * match m.received.sha256 == big.sha256
    * def pieces = C.youtubePieces(m.calls)
    * def dropped = pieces[mid - 1]
    * def next = pieces[mid]
    * match dropped.status == 0
    * assert dropped.kept > 0 && dropped.kept < dropped.length
    * match next.first == dropped.first + dropped.kept
    * match C.askedBefore(m.calls, next.seq).fields.received == next.first
    * match each pieces contains { id: '#(w.key)' }
    * match C.of(m.calls, 'upload_start') == '#[1]'

  Scenario: YouTube never answers the "how many bytes" question in the middle: it times out as an API call (60 s), then resumes
    * def nth = mid
    * fault({ platform: 'youtube', call: 'upload_status', kind: 'timeout', nth: nth })
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, gaps: 0, overlap_bytes: 0 }
    * match m.received.sha256 == big.sha256
    * def asks = C.of(m.calls, 'upload_status')
    * def hung = asks[nth - 1]
    * def after = asks[nth]
    * match hung.fault == 'timeout'
    # the API timeout (60 s) and the retry delay, not the 20-minute file timeout
    * assert after.at - hung.at >= 55000 && after.at - hung.at < 180000
    * match after.fields.received == (nth - 1) * chunk
    * match C.of(m.calls, 'upload_start') == '#[1]'

  Scenario: YouTube reads a piece in the middle and never answers: after the file timeout the piece is sent again from the byte YouTube has
    # A piece waits transfer-timeout-seconds for its answer (20 minutes by default): run with TRANSFER_TIMEOUT_SECONDS=60.
    * if (testFiles.transfer_timeout_seconds > 180) karate.abort()
    * fault({ platform: 'youtube', call: 'upload_piece', kind: 'timeout', nth: mid })
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, gaps: 0, overlap_bytes: 0 }
    * match m.received.sha256 == big.sha256
    * def pieces = C.youtubePieces(m.calls)
    * match pieces[mid - 1].fault == 'timeout'
    * match pieces[mid].first == pieces[mid - 1].first
    * assert pieces[mid].at - pieces[mid - 1].at >= (testFiles.transfer_timeout_seconds - 5) * 1000
    * match C.of(m.calls, 'upload_start') == '#[1]'
