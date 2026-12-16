@ignore
Feature: start a sign-in

  Scenario:
    Given url baseUrl
    And path 'api', 'platforms', platform, 'connect'
    And headers auth
    And request ''
    When method post
    Then status 200
    * def authorizationUrl = response.authorization_url
    * def state = authorizationUrl.split('state=')[1].split('&')[0]
    * def setCookie = karate.response.header('set-cookie')
