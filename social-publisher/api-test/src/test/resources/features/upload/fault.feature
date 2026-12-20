@ignore
Feature: set one fault in the mock

  Scenario:
    Given url mockUrl + '/mock/faults'
    And request body
    When method post
    Then status 200
