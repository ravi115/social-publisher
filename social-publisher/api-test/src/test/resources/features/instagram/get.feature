Feature: Instagram get a post by its id

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId

  Scenario: one call to Instagram with the account's token, no upload row
    Given url mockUrl + '/mock/seed'
    And request { platform: 'instagram', count: 5, ig_user_id: '1001' }
    When method post
    Then status 200
    Given url mockUrl + '/mock/objects'
    When method get
    Then status 200
    * def id = response.instagram.media[0].id
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'instagram', 'posts', id
    And headers auth
    When method get
    Then status 200
    And match response contains { id: '#(id)', permalink: '#string' }
    Given url mockUrl + '/mock/calls'
    And param platform = 'instagram'
    And param call = 'get_media'
    When method get
    Then status 200
    And match response.matched == 1
    And match response.calls[0].path contains id
    And match response.calls[0].token == '#string'
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    And match response.total == 0

  Scenario: an unknown id comes back with the platform's own status and message
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'instagram', 'posts', '999999999999'
    And headers auth
    When method get
    Then status 400
    And match response.source == 'PLATFORM'
    And match response.platform_status == 400
    And match response.detail contains 'does not exist'
