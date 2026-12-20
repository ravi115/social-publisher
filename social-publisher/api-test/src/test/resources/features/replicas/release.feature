@ignore
Feature: release the answers the mock holds

  Scenario:
    Given url mockUrl + '/mock/release'
    And request { platform: '#(platform)', call: '#(call)' }
    When method post
    Then status 200
    * def released = response.released
