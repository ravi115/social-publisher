@ignore
Feature: what the mock received for one upload key, and every call of one platform call (all of them)

  Scenario:
    Given url mockUrl + '/mock/received'
    And param upload = key
    When method get
    Then status 200
    * def received = response
    Given url mockUrl + '/mock/calls'
    And param platform = platform
    And param limit = 100000
    When method get
    Then status 200
    * def calls = response.calls
