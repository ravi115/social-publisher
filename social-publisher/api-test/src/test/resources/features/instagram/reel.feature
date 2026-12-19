Feature: Instagram reel

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId

  Scenario: a reel is posted once, with the caller's fields unchanged
    Given path 'api', 'accounts', accountId, 'instagram', 'reels'
    And headers auth
    And request { video_url: 'https://files.test/reel.mp4', caption: 'My caption #tag', share_to_feed: true }
    When method post
    Then status 202
    And match response == { upload_id: '#uuid', status: 'ACCEPTED' }
    * def uploadId = response.upload_id

    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(uploadId)' }
    * match done.upload.status == 'PUBLISHED'
    * match done.upload.post_id == '#string'
    * match done.upload.permalink contains 'instagram.com'
    * match done.upload.error == null

    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'create_container'
    When method get
    Then status 200
    And match response.matched == 1
    And match response.calls[0].fields.body contains { video_url: 'https://files.test/reel.mp4', caption: 'My caption #tag', share_to_feed: true, media_type: 'REELS' }

    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'media_publish'
    When method get
    Then status 200
    And match response.matched == 1

  Scenario: the container is still processing for a while, publish is called once
    Given url mockUrl + '/mock/faults'
    And request { platform: 'instagram', kind: 'container', inProgress: 3, final: 'FINISHED' }
    When method post
    Then status 200
    * url baseUrl
    Given path 'api', 'accounts', accountId, 'instagram', 'reels'
    And headers auth
    And request { video_url: 'https://files.test/reel.mp4' }
    When method post
    Then status 202
    * def uploadId = response.upload_id
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(uploadId)' }
    * match done.upload.status == 'PUBLISHED'
    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'media_publish'
    When method get
    Then status 200
    And match response.matched == 1
    * url baseUrl

  Scenario: the container ends in ERROR, publish is never called
    Given url mockUrl + '/mock/faults'
    And request { platform: 'instagram', kind: 'container', inProgress: 1, final: 'ERROR', message: 'Bad video' }
    When method post
    Then status 200
    * url baseUrl
    Given path 'api', 'accounts', accountId, 'instagram', 'reels'
    And headers auth
    And request { video_url: 'https://files.test/reel.mp4' }
    When method post
    Then status 202
    * def uploadId = response.upload_id
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(uploadId)' }
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'PLATFORM'
    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'media_publish'
    When method get
    Then status 200
    And match response.matched == 0

  Scenario Outline: a bad request is refused with 400 and the field named
    Given path 'api', 'accounts', accountId, 'instagram', '<path>'
    And headers auth
    And request <body>
    When method post
    Then status 400
    And match response.detail contains '<field>'

    Examples:
      | path      | body                                                         | field     |
      | reels     | { caption: 'x' }                                             | video_url |
      | reels     | { video_url: 'http://insecure.test/a.mp4' }                  | video_url |
      | images    | { caption: 'x' }                                             | image_url |
      | stories   | { image_url: 'https://a.test/a.jpg', video_url: 'https://a.test/a.mp4' } | exactly one |
      | carousels | { items: [ { image_url: 'https://a.test/a.jpg' } ] }         | items     |

  Scenario: an unknown account and another upload's id are 404
    Given path 'api', 'accounts', '11111111-1111-1111-1111-111111111111', 'instagram', 'reels'
    And headers auth
    And request { video_url: 'https://files.test/reel.mp4' }
    When method post
    Then status 404
    Given path 'api', 'accounts', accountId, 'uploads', '11111111-1111-1111-1111-111111111111'
    And headers auth
    When method get
    Then status 404
