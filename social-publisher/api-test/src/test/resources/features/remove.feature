@ignore
Feature: delete one thing

  @account
  Scenario:
    # An account with an unfinished upload cannot be disconnected (409); wait until its uploads end.
    * configure retry = { count: 120, interval: 500 }
    Given url baseUrl
    And path 'api', 'accounts', id
    And headers auth
    And retry until responseStatus == 204 || responseStatus == 404
    When method delete
    Then status 204

  @platform
  Scenario:
    Given url baseUrl
    And path 'api', 'platforms', platform
    And headers auth
    When method delete
    Then status 204
