Feature: a very large video to LinkedIn: multi-part, every part with its ETag, one post, faults in the middle

  # Runs only with BIG_FILE (run.sh). LinkedIn gives the parts (about 4 MB each; the mock uses 4 MB) and we send up to
  # chunk-mb of them per step. LinkedIn's video limit is unclear (500 MB, and 5 GB for fileSizeBytes, on the same page of
  # knowledgebase/curl/linkedin.md): the platform decides (docs/api.md), so the mock takes up to 5 GB.

  Background:
    * if (!testFiles.files || !testFiles.files.big) karate.abort()
    * def big = testFiles.files.big
    * def partBytes = 4194304
    * def partCount = Math.ceil(big.size / partBytes)
    * def mid = Math.floor(partCount / 2)
    * def C = call read('classpath:features/big/checks.js')
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'LINKEDIN' }
    * def accountId = connected.accountId
    * def fault = function(body) { karate.call('classpath:features/upload/fault.feature', { body: body }) }
    * def send =
      """
      function() {
        var r = karate.call('classpath:features/big/post.feature', { accountId: accountId, path: ['linkedin', 'videos'],
          body: { commentary: 'Big video', visibility: 'PUBLIC', distribution: { feedDistribution: 'MAIN_FEED' }, video_url: big.url, title: big.name } });
        return karate.call('classpath:features/big/watch.feature', { accountId: accountId, uploadId: r.uploadId, platform: 'linkedin', maxMinutes: 40 });
      }
      """
    * def mockSide = function(key) { return karate.call('classpath:features/big/received.feature', { key: key, platform: 'linkedin' }) }

  Scenario: every part arrives in order with its ETag, the upload is finished once, then one post, with progress while it moves
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * match w.upload.post_id == '#regex urn:li:share:.+'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, out_of_order: false, conflict: false, resends: 0 }
    * match m.received.bytes == big.size
    * match m.received.sha256 == big.sha256
    * def parts = C.linkedinParts(m.calls)
    * match parts == '#[partCount]'
    * def wrong = parts.filter(function(p, i) { return p.index != i || p.status != 200 })
    * match wrong == []
    * def finish = C.of(m.calls, 'finalize_video')
    * match finish == '#[1]'
    * match finish[0].fields contains { all_parts_received: true, etags_ok: true }
    * match C.of(m.calls, 'post_create') == '#[1]'
    * def p = C.progress(w.samples, big.size)
    * assert p.midSamples > 0
    * match p.decreases == 0
    * karate.log('LinkedIn', big.size, 'bytes in', partCount, 'parts,', w.seconds, 's =', C.mb(big.size, w.seconds), 'MB/s')

  Scenario: a 5xx on a part in the middle: retried, the parts of that step not saved are sent again to the same address, the bytes still exact
    * fault({ platform: 'linkedin', call: 'upload_part', kind: 'fail', status: 503, message: 'Service Unavailable', nth: mid })
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, out_of_order: false, conflict: false }
    * match m.received.bytes == big.size
    * match m.received.sha256 == big.sha256
    * def parts = C.linkedinParts(m.calls)
    # the call that failed is the one for part mid - 1 (parts go in order); the mock saved nothing for it
    * def failed = parts[mid - 1]
    * match failed.status == 503
    * def again = parts.filter(function(p) { return p.index == mid - 1 && p.status == 200 })
    * match again == '#[1]'
    * assert again[0].at - failed.at >= 900
    * def resent = parts.length - partCount - 1
    * karate.log('LinkedIn re-sent', resent, 'parts already received in the failed step')
    * assert resent >= 0 && resent * partBytes < testFiles.chunk_mb * 1048576
    * match C.of(m.calls, 'init_video') == '#[1]'
    * match C.of(m.calls, 'finalize_video') == '#[1]'
    * match C.of(m.calls, 'post_create') == '#[1]'

  Scenario: a 4xx on a part in the middle fails at once with LinkedIn's message: no finish, no post
    * fault({ platform: 'linkedin', call: 'upload_part', kind: 'fail', status: 400, message: 'Part rejected in the middle', nth: mid })
    * def w = send()
    * match w.upload.status == 'FAILED'
    * match w.upload.error.source == 'PLATFORM'
    * match w.upload.error.status == 400
    * match w.upload.error.detail contains 'Part rejected in the middle'
    * def m = mockSide(w.key)
    * match C.linkedinParts(m.calls) == '#[mid]'
    * match m.received.complete == false
    * match C.of(m.calls, 'finalize_video') == '#[0]'
    * match C.of(m.calls, 'post_create') == '#[0]'

  Scenario: the connection drops on a part in the middle: retried, the bytes still exact, one post
    * fault({ platform: 'linkedin', call: 'upload_part', kind: 'drop', nth: mid })
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, out_of_order: false, conflict: false }
    * match m.received.sha256 == big.sha256
    * def parts = C.linkedinParts(m.calls)
    * match parts[mid - 1].status == 0
    * match C.of(m.calls, 'post_create') == '#[1]'

  Scenario: LinkedIn reads a part in the middle and never answers: after the file timeout it is sent again, the bytes still exact
    # A part waits transfer-timeout-seconds for its answer (20 minutes by default): run with TRANSFER_TIMEOUT_SECONDS=60.
    * if (testFiles.transfer_timeout_seconds > 180) karate.abort()
    * fault({ platform: 'linkedin', call: 'upload_part', kind: 'timeout', nth: mid })
    * def w = send()
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true, out_of_order: false, conflict: false }
    * match m.received.sha256 == big.sha256
    * def parts = C.linkedinParts(m.calls)
    * match parts[mid - 1].fault == 'timeout'
    * match C.of(m.calls, 'post_create') == '#[1]'

  Scenario: the post call fails after the whole file was sent: FAILED with the interrupted message, POST /rest/posts never repeated
    * fault({ platform: 'linkedin', call: 'post_create', kind: 'fail', status: 503, message: 'Service Unavailable', nth: 1 })
    * def w = send()
    * match w.upload.status == 'FAILED'
    * match w.upload.error.detail contains 'interrupted while posting'
    * def m = mockSide(w.key)
    * match m.received contains { complete: true }
    * match m.received.sha256 == big.sha256
    * match C.of(m.calls, 'finalize_video') == '#[1]'
    # several retry delays later, still one call
    * java.lang.Thread.sleep(8000)
    * def again = mockSide(w.key)
    * match C.of(again.calls, 'post_create') == '#[1]'
