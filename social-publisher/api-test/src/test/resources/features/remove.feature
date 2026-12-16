@ignore
Feature: delete one thing

  @account
  Scenario:
    Given url baseUrl
    And path 'api', 'accounts', id
    And headers auth
    When method delete
    Then status 204

  @platform
  Scenario:
    Given url baseUrl
    And path 'api', 'platforms', platform
    And headers auth
    When method delete
    Then status 204
