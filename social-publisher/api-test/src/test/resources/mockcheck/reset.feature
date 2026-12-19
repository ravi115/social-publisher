@ignore
Feature: reset the mock

  Scenario:
    Given url mockUrl + '/mock/reset'
    When method post
    Then status 200
