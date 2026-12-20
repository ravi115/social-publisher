Feature: a platform error is stored short, as JSON, without a stack trace

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    * def fault = function(body) { karate.call('classpath:features/upload/fault.feature', { body: body }) }

  Scenario: a huge JSON error from the platform is cut to at most 2,000 characters
    * def huge = new Array(6001).join('x')
    * fault({ platform: 'instagram', call: 'create_container', kind: 'fail', status: 400, message: '#(huge)', nth: 1 })
    * def done = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)' }
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'PLATFORM'
    * def text = karate.toString(done.upload.error)
    * assert text.length <= 2000
    * def reparsed = karate.fromString(text)
    * match reparsed == '#object'
    * match text !contains 'Exception'
    * match text !contains '\tat '
    * match text !contains 'com.socialpublisher'

  Scenario: an HTML page from a proxy is stored as a short JSON error
    * def page = '<html><head><title>400 Bad Request</title></head><body><h1>Bad Request</h1>' + new Array(4001).join('<p>proxy page</p>') + '</body></html>'
    * fault({ platform: 'instagram', call: 'create_container', kind: 'fail', status: 400, html: '#(page)', nth: 1 })
    * def done = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)' }
    * match done.upload.status == 'FAILED'
    * match done.upload.error == '#object'
    * match done.upload.error.source == 'PLATFORM'
    * def text = karate.toString(done.upload.error)
    * assert text.length <= 2000
    * match text !contains 'Exception'
    * match text !contains '\tat '
    # the same error is what the list shows
    Given path 'api', 'accounts', accountId, 'uploads'
    And param status = 'FAILED'
    And headers auth
    When method get
    Then status 200
    And match response.items[0].error == '#object'
    And assert karate.toString(response.items[0].error).length <= 2000

  Scenario: request, upload_uri and file links are in no response and no log line
    * def secret = 'secret-link-' + java.util.UUID.randomUUID()
    * def caption = 'confidential-caption-' + java.util.UUID.randomUUID()
    # Instagram: the caller's link and caption are in the request column
    * def ig = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)', caption: '#(caption)' }
    * match ig.upload.status == 'PUBLISHED'
    * def igText = karate.toString(ig.upload)
    * match igText !contains 'files.test'
    * match igText !contains caption
    * match ig.upload == { upload_id: '#uuid', platform: 'INSTAGRAM', post_type: 'REEL', status: 'PUBLISHED', post_id: '#string', permalink: '#string', error: null, created_at: '#string', updated_at: '#string' }
    # YouTube: the file link and the upload address
    * def yt = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * def link = mockUrlForApp + '/files/range/' + secret + '.mp4?size=5000'
    Given path 'api', 'accounts', yt.accountId, 'youtube', 'videos'
    And headers auth
    And request { video_url: '#(link)', snippet: { title: '#(caption)', categoryId: '22' } }
    When method post
    Then status 202
    * def responseText = karate.toString(response)
    * def ytDone = call read('classpath:features/upload/wait.feature') { accountId: '#(yt.accountId)', uploadId: '#(response.upload_id)' }
    * match ytDone.upload.status == 'PUBLISHED'
    * def sessionId = call read('classpath:features/upload/session.feature')
    Given path 'api', 'accounts', yt.accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    * def listText = karate.toString(response)
    * def statusText = karate.toString(ytDone.upload)
    * def shown = [ responseText, listText, statusText ]
    * match each shown !contains secret
    * match each shown !contains 'upload_uri'
    * match each shown !contains 'request'
    * match each shown !contains sessionId.id
    * match each shown !contains caption
    # the replica's log
    * def logs = ''
    * eval for (var i = 0; i < replicaContainers.length; i++) logs += karate.exec('docker logs ' + replicaContainers[i])
    * assert logs.length > 0
    * match logs !contains secret
    * match logs !contains caption
    * match logs !contains sessionId.id
    * match logs !contains 'files.test/reel.mp4'
    * match logs !contains 'api-test-key'
