@ignore
Feature: a clean application and mock, one platform registered, one account connected

  Scenario:
    * call read('classpath:features/reset.feature')
    * call read('classpath:mockcheck/reset.feature')
    * call read('classpath:features/register.feature') { platform: '#(platform)' }
    * call read('classpath:features/sign-in.feature') { platform: '#(platform)', code: 'ok' }
    Given url baseUrl
    And path 'api', 'accounts'
    And param platform = platform
    And headers auth
    When method get
    Then status 200
    * def accountId = response[0].id
