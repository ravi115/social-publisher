@ignore
Feature: the registration of one platform

  Scenario:
    Given url baseUrl
    And path 'api', 'platforms', 'name', platform
    And headers auth
    When method get
    Then status 200
