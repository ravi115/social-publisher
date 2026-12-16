@ignore
Feature: connect, then return from the platform with a code

  Scenario:
    * def started = call read('connect.feature') { platform: '#(platform)' }
    Given url baseUrl
    And path 'callback', platform.toLowerCase()
    And param code = code
    And param state = started.state
    And header Cookie = 'oauth_state=' + started.state
    When method get
    Then status 302
    * def location = karate.response.header('location')
