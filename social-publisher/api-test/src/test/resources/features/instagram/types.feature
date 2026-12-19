Feature: Instagram image, story, carousel, and listing posts

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId

  Scenario: an image
    Given path 'api', 'accounts', accountId, 'instagram', 'images'
    And headers auth
    And request { image_url: 'https://files.test/a.jpg', caption: 'A picture', alt_text: 'What it shows' }
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)' }
    * match done.upload.status == 'PUBLISHED'
    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'create_container'
    When method get
    Then status 200
    And match response.calls[0].fields.body contains { image_url: 'https://files.test/a.jpg', caption: 'A picture', alt_text: 'What it shows' }
    And match response.calls[0].fields.body.media_type == '#notpresent'

  Scenario: a story with a video
    Given path 'api', 'accounts', accountId, 'instagram', 'stories'
    And headers auth
    And request { video_url: 'https://files.test/s.mp4' }
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)' }
    * match done.upload.status == 'PUBLISHED'
    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'create_container'
    When method get
    Then status 200
    And match response.calls[0].fields.body.media_type == 'STORIES'

  Scenario: a carousel creates one container per item, then the parent, then publishes once
    Given path 'api', 'accounts', accountId, 'instagram', 'carousels'
    And headers auth
    And request { caption: 'Two', items: [ { image_url: 'https://files.test/1.jpg', alt_text: 'First' }, { video_url: 'https://files.test/2.mp4' } ] }
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)' }
    * match done.upload.status == 'PUBLISHED'
    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'create_container'
    When method get
    Then status 200
    And match response.matched == 3
    And match response.calls[0].fields.body contains { image_url: 'https://files.test/1.jpg', is_carousel_item: true }
    And match response.calls[1].fields.body contains { video_url: 'https://files.test/2.mp4', is_carousel_item: true, media_type: 'VIDEO' }
    And match response.calls[2].fields.body contains { media_type: 'CAROUSEL', caption: 'Two' }
    And match response.calls[2].fields.body.children == '#[2]'
    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'media_publish'
    When method get
    Then status 200
    And match response.matched == 1

  Scenario: list posts page by page, and get one
    Given url mockUrl + '/mock/seed'
    And request { platform: 'instagram', count: 60, ig_user_id: '1001' }
    When method post
    Then status 200
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'instagram', 'posts'
    And param limit = 25
    And headers auth
    When method get
    Then status 200
    And match response.data == '#[25]'
    * def after = response.paging.cursors.after
    Given path 'api', 'accounts', accountId, 'instagram', 'posts'
    And param limit = 25
    And param after = after
    And headers auth
    When method get
    Then status 200
    And match response.data == '#[25]'
    * def first = response.data[0].id
    Given path 'api', 'accounts', accountId, 'instagram', 'posts', first
    And headers auth
    When method get
    Then status 200
    And match response contains { id: '#(first)', permalink: '#string' }
    Given path 'api', 'accounts', accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    And match response.total == 0
