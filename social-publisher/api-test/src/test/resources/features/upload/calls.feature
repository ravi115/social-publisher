@ignore
Feature: the calls the mock received for one platform call

  Scenario:
    Given url mockUrl + '/mock/calls'
    And param platform = platform
    And param call = call
    When method get
    Then status 200
    * def calls = response.calls
