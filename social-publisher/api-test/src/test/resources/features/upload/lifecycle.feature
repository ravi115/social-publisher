Feature: disconnect with an unfinished upload, and the same request twice

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    * def calls =
      """
      function(call) {
        var r = karate.call('classpath:features/upload/calls.feature', { platform: 'instagram', call: call });
        return r.calls;
      }
      """

  Scenario: disconnect is 409 while an upload runs, then 204 and the uploads are gone
    Given url mockUrl + '/mock/faults'
    And request { platform: 'instagram', kind: 'container', inProgress: 4, final: 'FINISHED' }
    When method post
    Then status 200
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'instagram', 'reels'
    And headers auth
    And request { video_url: 'https://files.test/reel.mp4' }
    When method post
    Then status 202
    * def uploadId = response.upload_id
    Given path 'api', 'accounts', accountId
    And headers auth
    When method delete
    Then status 409
    # it ends, then the account can go
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(uploadId)' }
    * match done.upload.status == 'PUBLISHED'
    Given path 'api', 'accounts', accountId
    And headers auth
    When method delete
    Then status 204
    Given path 'api', 'accounts', accountId, 'uploads', uploadId
    And headers auth
    When method get
    Then status 404
    Given path 'api', 'accounts', accountId, 'uploads'
    And headers auth
    When method get
    Then status 404
    # no account is left, so the platform can be removed (its uploads are gone with the account)
    Given path 'api', 'platforms', 'instagram'
    And headers auth
    When method delete
    Then status 204

  Scenario: the same request sent twice is two uploads and two posts
    * def one = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)', caption: 'same' }
    * def two = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)', caption: 'same' }
    * match one.upload.status == 'PUBLISHED'
    * match two.upload.status == 'PUBLISHED'
    * assert one.uploadId != two.uploadId
    * assert one.upload.post_id != two.upload.post_id
    * match calls('create_container') == '#[2]'
    * match calls('media_publish') == '#[2]'
    Given url mockUrl + '/mock/objects'
    When method get
    Then status 200
    And match response.instagram.media == '#[2]'
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    And match response.total == 2
