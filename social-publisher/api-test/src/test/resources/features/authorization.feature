Feature: authorization

  Background:
    * url baseUrl

  Scenario Outline: <method> <path> needs the right key
    Given path '<path>'
    And request ''
    When method <method>
    Then status 401
    And match response == { title: 'Unauthorized', status: 401, detail: 'Missing or wrong X-API-Key' }
    Given path '<path>'
    And header X-API-Key = 'wrong'
    And request ''
    When method <method>
    Then status 401

    Examples:
      | method | path                                                 |
      | get    | api/platforms                                        |
      | post   | api/platforms                                        |
      | get    | api/platforms/supported                              |
      | get    | api/platforms/youtube                                |
      | put    | api/platforms/youtube                                |
      | delete | api/platforms/youtube                                |
      | put    | api/platforms/youtube/status                         |
      | post   | api/platforms/youtube/connect                        |
      | get    | api/accounts                                         |
      | get    | api/accounts/00000000-0000-0000-0000-000000000000    |
      | delete | api/accounts/00000000-0000-0000-0000-000000000000    |

  Scenario Outline: <path> is open
    Given path '<path>'
    When method get
    Then status 200

    Examples:
      | path                   |
      | swagger-ui/index.html  |
      | social-publisher.yaml  |
      | actuator/health        |

  Scenario: a client that accepts only application/json still gets the error
    Given path 'api/accounts/00000000-0000-0000-0000-000000000000/youtube/videos/none'
    And header X-API-Key = auth['X-API-Key']
    And header Accept = 'application/json'
    When method delete
    Then status 404
    And match response.status == 404
