@ignore
Feature: register one platform

  Scenario:
    Given url baseUrl
    And path 'api', 'platforms'
    And headers auth
    And request { platform: '#(platform)', app_config: '#(configs[platform])' }
    When method post
    Then status 201
