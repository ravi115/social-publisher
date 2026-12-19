@ignore
Feature: the SHA-256 of a mock file

  Scenario:
    Given url mockUrl + '/mock/file-sha256'
    And param name = name
    And param size = size
    When method get
    Then status 200
    * def sha = response.sha256
