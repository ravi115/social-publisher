Feature: a very large reel to Instagram: Instagram reads the link itself, we only wait for its container

  # We send Instagram the link, never the bytes (docs/api.md); the mock, like Instagram, downloads it (fault kind fetch) and
  # records its size and SHA-256. The reel limit is 300 MB (knowledgebase/curl/instagram.md, "File limits") unless INSTAGRAM_MAX_MB
  # raises it; the big file is sent when it fits, else the 100 MB test file, and a bigger big file is the over-limit case.

  Background:
    * if (!testFiles.files || !testFiles.files.big) karate.abort()
    * def big = testFiles.files.big
    * def maxMb = java.lang.System.getenv('INSTAGRAM_MAX_MB')
    * def limit = (maxMb ? parseInt(maxMb) : 300) * 1048576
    * def fits = big.size <= limit ? big : testFiles.files['100mb']
    * def connect = testFiles.host_endpoint.replace('http://', '')
    * def C = call read('classpath:features/big/checks.js')
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    * def fault = function(body) { karate.call('classpath:features/upload/fault.feature', { body: body }) }
    * def fetchAs = function(extra) { fault(karate.merge({ platform: 'instagram', kind: 'fetch', connect: connect, maxBytes: limit }, extra || {})) }
    * def send =
      """
      function(file) {
        var r = karate.call('classpath:features/big/post.feature', { accountId: accountId, path: ['instagram', 'reels'],
          body: { video_url: file.url, caption: 'Big reel ' + file.name } });
        return karate.call('classpath:features/big/watch.feature', { accountId: accountId, uploadId: r.uploadId, platform: 'instagram', maxMinutes: 20 });
      }
      """
    * def mockSide = function(key) { return karate.call('classpath:features/big/received.feature', { key: key, platform: 'instagram' }) }
    * def objects = function() { return karate.call('classpath:features/big/get.feature', { address: mockUrl + '/mock/objects' }).body.instagram }

  Scenario: a reel under the limit: Instagram read every byte of the link, one container, one post
    * fetchAs({ minSeconds: 4 })
    * def w = send(fits)
    * match w.upload.status == 'PUBLISHED'
    * match w.upload.permalink contains 'instagram.com/reel/'
    * def m = mockSide(w.key)
    * match m.received.complete == true
    * match m.received.bytes == fits.size
    * match m.received.sha256 == fits.sha256
    * match C.of(m.calls, 'create_container') == '#[1]'
    * match C.of(m.calls, 'media_publish') == '#[1]'
    * match C.progress(w.samples, fits.size).statuses contains 'PROCESSING'
    * match objects().media == '#[1]'
    * karate.log('Instagram read', fits.size, 'bytes; the upload took', w.seconds, 's')

  Scenario: a reel over the limit: Instagram's container ends in ERROR, the upload is FAILED with its message, nothing is published
    * if (big.size <= limit) karate.abort()
    * fetchAs()
    * def w = send(big)
    * match w.upload.status == 'FAILED'
    * match w.upload.error.source == 'PLATFORM'
    * match w.upload.error.detail contains 'too large'
    * def m = mockSide(w.key)
    * match C.of(m.calls, 'media_publish') == '#[0]'
    * match objects().media == '#[0]'

  Scenario: a 5xx while Instagram is still reading the file: retried, the same container, one post, the bytes exact
    * fetchAs({ minSeconds: 6 })
    * fault({ platform: 'instagram', call: 'container_status', kind: 'fail', status: 500, message: 'An unexpected error has occurred', nth: 2 })
    * def w = send(fits)
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received.sha256 == fits.sha256
    * def asks = C.of(m.calls, 'container_status')
    * match asks[1].status == 500
    * match C.of(m.calls, 'create_container') == '#[1]'
    * match C.of(m.calls, 'media_publish') == '#[1]'
    * match objects().media == '#[1]'

  Scenario: a 4xx while Instagram is reading the file fails at once with its message, nothing is published
    * fetchAs({ minSeconds: 6 })
    * fault({ platform: 'instagram', call: 'container_status', kind: 'fail', status: 400, message: 'Unsupported get request in the middle', nth: 2 })
    * def w = send(fits)
    * match w.upload.status == 'FAILED'
    * match w.upload.error.status == 400
    * match w.upload.error.detail contains 'Unsupported get request in the middle'
    * def m = mockSide(w.key)
    * match C.of(m.calls, 'container_status') == '#[2]'
    * match C.of(m.calls, 'media_publish') == '#[0]'

  Scenario: Instagram never answers a status check while it reads the file: after the API timeout it is asked again, one post
    * fetchAs({ minSeconds: 6 })
    * fault({ platform: 'instagram', call: 'container_status', kind: 'timeout', nth: 2 })
    * def w = send(fits)
    * match w.upload.status == 'PUBLISHED'
    * def m = mockSide(w.key)
    * match m.received.sha256 == fits.sha256
    * def asks = C.of(m.calls, 'container_status')
    * assert asks[2].at - asks[1].at >= 55000 && asks[2].at - asks[1].at < 180000
    * match C.of(m.calls, 'media_publish') == '#[1]'

  Scenario: the link breaks in the middle of Instagram's download: the container ends in ERROR, FAILED with its message
    * def half = Math.floor(fits.size / 2)
    * fetchAs({ cutAt: half })
    * def w = send(fits)
    * match w.upload.status == 'FAILED'
    * match w.upload.error.source == 'PLATFORM'
    * match w.upload.error.detail contains 'could not be fetched'
    * def m = mockSide(w.key)
    * match m.received.bytes == half
    * match C.of(m.calls, 'media_publish') == '#[0]'
