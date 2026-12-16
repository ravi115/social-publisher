Feature: platform registration

  Background:
    * call read('reset.feature')
    * url baseUrl
    * configure headers = auth

  Scenario Outline: register <name>
    Given path 'api', 'platforms'
    And request { platform: '<name>', app_config: '#(configs.<platform>)' }
    When method post
    Then status 201
    And match response.platform == '<platform>'
    And match response.callback_url contains '/callback/' + '<platform>'.toLowerCase()
    And match response.enabled == true
    And match response.app_config.client_secret == '#notpresent'
    And match response.message == '#notpresent'

    Examples:
      | name      | platform  |
      | youtube   | YOUTUBE   |
      | LinkedIn  | LINKEDIN  |
      | INSTAGRAM | INSTAGRAM |

  Scenario: unknown platform
    Given path 'api', 'platforms'
    And request { platform: 'SPOTIFY', app_config: { client_id: 'a' } }
    When method post
    Then status 400
    And match response.detail contains 'Invalid platform type'
    Given path 'api', 'platforms', 'name', 'spotify'
    When method get
    Then status 400
    And match response.detail contains 'Invalid platform type'

  Scenario Outline: <platform> without <key>
    * copy config = configs.<platform>
    * remove config.<key>
    Given path 'api', 'platforms'
    And request { platform: '<platform>', app_config: '#(config)' }
    When method post
    Then status 400
    And match response.detail contains '<key>'

    Examples:
      | platform  | key           |
      | YOUTUBE   | client_id     |
      | YOUTUBE   | client_secret |
      | YOUTUBE   | scope         |
      | LINKEDIN  | client_id     |
      | LINKEDIN  | client_secret |
      | LINKEDIN  | scope         |
      | INSTAGRAM | client_id     |
      | INSTAGRAM | client_secret |
      | INSTAGRAM | config_id     |
      | INSTAGRAM | api_version   |

  Scenario Outline: LinkedIn without the header <key>
    * copy config = configs.LINKEDIN
    * eval delete config['<key>']
    Given path 'api', 'platforms'
    And request { platform: 'LINKEDIN', app_config: '#(config)' }
    When method post
    Then status 400
    And match response.detail contains '<key>'

    Examples:
      | key                       |
      | Linkedin-Version          |
      | X-Restli-Protocol-Version |

  Scenario: life of a registration
    Given path 'api', 'platforms', 'supported'
    When method get
    Then status 200
    And match response[*].platform == ['YOUTUBE', 'LINKEDIN', 'INSTAGRAM']
    And match each response contains { registered: false }
    And match each response contains { enabled: '#notpresent' }

    * def created = call read('register.feature') { platform: 'YOUTUBE' }
    * def id = created.response.id
    Given path 'api', 'platforms'
    And request { platform: 'YouTube', app_config: '#(configs.YOUTUBE)' }
    When method post
    Then status 409

    Given path 'api', 'platforms', 'supported'
    When method get
    Then status 200
    And match response[0] == { platform: 'YOUTUBE', registered: true, enabled: true, app_config: { client_id: '', client_secret: '', scope: '' }, post_types: ['VIDEO'], operations: ['PUBLISH', 'GET', 'DELETE'] }

    Given path 'api', 'platforms', id
    When method get
    Then status 200
    * def byId = response
    Given path 'api', 'platforms', 'name', 'youtube'
    When method get
    Then status 200
    And match response == byId
    Given path 'api', 'platforms'
    When method get
    Then status 200
    And match response == [ '#(byId)' ]

    Given path 'api', 'platforms', id
    And request { app_config: { client_id: 'new-id', client_secret: 's', scope: 'x' } }
    When method put
    Then status 200
    And match response.app_config == { client_id: 'new-id', scope: 'x' }
    And match response.updated_at != byId.updated_at

    Given path 'api', 'platforms', id, 'status'
    And request { enabled: false, message: 'Down for a while' }
    When method put
    Then status 200
    And match response contains { enabled: false, message: 'Down for a while' }
    Given path 'api', 'platforms', id, 'status'
    And request { enabled: false }
    When method put
    Then status 200
    And match response.message == 'YOUTUBE is currently unavailable. We are working on it.'
    Given path 'api', 'platforms', id, 'status'
    And request { enabled: true }
    When method put
    Then status 200
    And match response.enabled == true
    And match response.message == '#notpresent'

    Given path 'api', 'platforms', id
    When method delete
    Then status 204
    Given path 'api', 'platforms', id
    When method get
    Then status 404
    Given path 'api', 'platforms', id
    And request { app_config: '#(configs.YOUTUBE)' }
    When method put
    Then status 404
    Given path 'api', 'platforms', id
    When method delete
    Then status 404
    Given path 'api', 'platforms', 'name', 'youtube'
    When method get
    Then status 404
