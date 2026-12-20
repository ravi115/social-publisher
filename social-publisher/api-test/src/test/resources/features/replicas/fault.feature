@ignore
Feature: set one fault on the mock

  Scenario:
    Given url mockUrl + '/mock/faults'
    And request spec
    When method post
    Then status 200
