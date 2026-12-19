Feature: the mock's control API as a Karate feature uses it (also the example for the upload features)

  Background:
    * url mockUrl
    * call read('classpath:mockcheck/reset.feature')

  Scenario: a fault, a call, the call log, and bytes received
    # fail the 2nd Instagram container call with 503
    Given path 'mock/faults'
    And request { platform: 'instagram', call: 'create_container', kind: 'fail', status: 503, nth: 2 }
    When method post
    Then status 200

    Given url mockUrl + '/v27.0/1001/media'
    And header Authorization = 'Bearer tok-1'
    And request { image_url: 'https://x.test/a.jpg', caption: 'one' }
    When method post
    Then status 200
    * def containerId = response.id

    Given url mockUrl + '/v27.0/1001/media'
    And header Authorization = 'Bearer tok-1'
    And request { image_url: 'https://x.test/a.jpg' }
    When method post
    Then status 503

    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'create_container'
    When method get
    Then status 200
    And match response.matched == 2
    And match response.calls[0].fields.body.caption == 'one'
    And match response.calls[1].fault == 'fail'
    And match response.counts['instagram.create_container'] == 2

    # the deterministic file host: the SHA-256 a test can read before the app reads the file
    Given url mockUrl + '/mock/file-sha256'
    And param name = 'a.mp4'
    And param size = 5000
    When method get
    Then status 200
    And match response.sha256 == '#regex [0-9a-f]{64}'

    Given url mockUrl + '/files/range/a.mp4'
    And param size = 5000
    And header Range = 'bytes=0-9'
    When method get
    Then status 206
    And match header Content-Range == 'bytes 0-9/5000'

    # test files from run.sh are optional here
    * def hasFiles = karate.get('testFiles') != null
    * match hasFiles == true
    * match replicaUrls == '#array'
