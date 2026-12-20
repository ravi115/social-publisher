Feature: list uploads

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    * def send = function(path, body) { var r = karate.call('classpath:features/upload/send.feature', { accountId: accountId, path: path, body: body }); return r.upload }

  Scenario: filters, paging and the newest first
    * def a = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)', caption: 'first' }
    * def b = send('images', { image_url: 'https://files.test/a.jpg' })
    * def c = send('reels', { video_url: 'https://files.test/reel.mp4' })
    Given url mockUrl + '/mock/faults'
    And request { platform: 'instagram', call: 'create_container', kind: 'fail', status: 400, message: 'bad image', nth: 4 }
    When method post
    Then status 200
    * url baseUrl
    * def d = send('images', { image_url: 'https://files.test/b.jpg' })
    * match d.status == 'FAILED'

    Given path 'api', 'accounts', accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    And match response contains { page: 0, size: '#number', total: 4 }
    And match response.items == '#[4]'
    # newest first
    And match response.items[0].upload_id == d.upload_id
    And match response.items[3].upload_id == a.upload.upload_id
    * match each response.items contains { upload_id: '#uuid', platform: 'INSTAGRAM', post_type: '#string', status: '#string', created_at: '#string' }

    Given path 'api', 'accounts', accountId, 'uploads'
    And param status = 'FAILED'
    And headers auth
    When method get
    Then status 200
    And match response.total == 1
    And match response.items[0].upload_id == d.upload_id

    Given path 'api', 'accounts', accountId, 'uploads'
    And param status = 'PUBLISHED'
    And headers auth
    When method get
    Then status 200
    And match response.total == 3

    Given path 'api', 'accounts', accountId, 'uploads'
    And param post_type = 'IMAGE'
    And headers auth
    When method get
    Then status 200
    And match response.total == 2
    And match each response.items contains { post_type: 'IMAGE' }

    Given path 'api', 'accounts', accountId, 'uploads'
    And param platform = 'INSTAGRAM'
    And headers auth
    When method get
    Then status 200
    And match response.total == 4

    Given path 'api', 'accounts', accountId, 'uploads'
    And param platform = 'YOUTUBE'
    And headers auth
    When method get
    Then status 200
    And match response.total == 0
    And match response.items == []

    Given path 'api', 'accounts', accountId, 'uploads'
    And param size = 2
    And param page = 1
    And headers auth
    When method get
    Then status 200
    And match response contains { page: 1, size: 2, total: 4 }
    And match response.items == '#[2]'
    And match response.items[0].upload_id == b.upload_id
    And match response.items[1].upload_id == a.upload.upload_id

    Given path 'api', 'accounts', accountId, 'uploads'
    And param size = 2
    And param page = 2
    And headers auth
    When method get
    Then status 200
    And match response.items == []

  Scenario: a size over 200 is refused
    Given path 'api', 'accounts', accountId, 'uploads'
    And param size = 201
    And headers auth
    When method get
    Then status 400
    Given path 'api', 'accounts', accountId, 'uploads'
    And param size = 200
    And headers auth
    When method get
    Then status 200
