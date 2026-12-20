Feature: an upload is refused when the account cannot take it

  Scenario: an account of another platform is 400, and nothing is saved
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    Given url baseUrl
    And path 'api', 'accounts', connected.accountId, 'instagram', 'reels'
    And headers auth
    And request { video_url: 'https://files.test/reel.mp4' }
    When method post
    Then status 400
    Given path 'api', 'accounts', connected.accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    And match response.total == 0

  Scenario: an account that is not CONNECTED is 409
    * call read('classpath:features/reset.feature')
    * call read('classpath:features/register.feature') { platform: 'LINKEDIN' }
    * call read('classpath:features/sign-in.feature') { platform: 'LINKEDIN', code: 'short' }
    * java.lang.Thread.sleep(2000)
    Given url baseUrl
    And path 'api', 'accounts'
    And headers auth
    When method get
    Then status 200
    And match response[0].status == 'EXPIRED'
    * def accountId = response[0].id
    Given path 'api', 'accounts', accountId, 'linkedin', 'texts'
    And headers auth
    And request { commentary: 'Hello', visibility: 'PUBLIC', distribution: { feedDistribution: 'MAIN_FEED' } }
    When method post
    Then status 409
    Given path 'api', 'accounts', accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    And match response.total == 0
    * call read('classpath:features/reset.feature')

  Scenario: a disabled platform is 503 with its message
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    Given url baseUrl
    And path 'api', 'platforms', 'instagram', 'status'
    And headers auth
    And request { enabled: false, message: 'Back soon' }
    When method put
    Then status 200
    Given path 'api', 'accounts', connected.accountId, 'instagram', 'reels'
    And headers auth
    And request { video_url: 'https://files.test/reel.mp4' }
    When method post
    Then status 503
    And match response.detail == 'Back soon'
    Given path 'api', 'accounts', connected.accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    And match response.total == 0
