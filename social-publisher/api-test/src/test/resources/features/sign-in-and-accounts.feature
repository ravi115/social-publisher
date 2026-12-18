Feature: sign-in and accounts

  Background:
    * call read('reset.feature')
    * url baseUrl

  Scenario Outline: connect <platform>
    * call read('register.feature') { platform: '<platform>' }
    * def started = call read('connect.feature') { platform: '<platform>' }
    * match started.authorizationUrl contains 'client_id=<clientId>'
    * match started.authorizationUrl contains 'callback'
    * match started.setCookie contains 'oauth_state=' + started.state
    * match started.setCookie contains 'HttpOnly'
    * def done = call read('sign-in.feature') { platform: '<platform>', code: 'ok' }
    * match done.location contains 'connected=<platform>'
    * call read('sign-in.feature') { platform: '<platform>', code: 'ok' }
    Given path 'api', 'accounts'
    And param platform = '<platform>'
    And headers auth
    When method get
    Then status 200
    And match response == '#[1]'
    And match response[0] contains { platform: '<platform>', status: 'CONNECTED', external_id: '<externalId>' }
    And match response[0].access_token == '#notpresent'
    And match response[0].refresh_token == '#notpresent'
    * def id = response[0].id

    Given path 'api', 'accounts', id
    And headers auth
    When method get
    Then status 200

    * def registration = call read('register-get.feature') { platform: '<platform>' }
    Given path 'api', 'platforms', '<platform>'
    And headers auth
    When method delete
    Then status 409

    Given path 'api', 'accounts', id
    And headers auth
    When method delete
    Then status 204
    Given path 'api', 'accounts', id
    And headers auth
    When method get
    Then status 404

    Examples:
      | platform  | clientId | externalId |
      | YOUTUBE   | yt-id    | UC1        |
      | LINKEDIN  | li-id    | li-ok      |
      | INSTAGRAM | ig-id    | 1001       |

  Scenario: one Instagram sign-in with two accounts
    * call read('register.feature') { platform: 'INSTAGRAM' }
    * call read('sign-in.feature') { platform: 'INSTAGRAM', code: 'two' }
    Given path 'api', 'accounts'
    And headers auth
    When method get
    Then status 200
    And match response == '#[2]'
    And match response[*].external_id == ['1001', '1002']

  Scenario Outline: <platform> sign-in with code <code> ends in <error>
    * call read('register.feature') { platform: '<platform>' }
    * def done = call read('sign-in.feature') { platform: '<platform>', code: '<code>' }
    * match done.location contains 'error=<error>'
    Given path 'api', 'accounts'
    And headers auth
    When method get
    Then status 200
    And match response == []

    Examples:
      | platform  | code   | error       |
      | YOUTUBE   | noperm | permissions |
      | LINKEDIN  | noperm | permissions |
      | INSTAGRAM | noperm | permissions |
      | YOUTUBE   | bad    | platform    |
      | LINKEDIN  | bad    | platform    |
      | INSTAGRAM | bad    | platform    |
      | INSTAGRAM | none   | platform    |

  Scenario: cancelled, expired and reused sign-ins
    * call read('register.feature') { platform: 'YOUTUBE' }
    * def started = call read('connect.feature') { platform: 'YOUTUBE' }
    Given path 'callback', 'youtube'
    And param error = 'access_denied'
    And param state = started.state
    And header Cookie = 'oauth_state=' + started.state
    When method get
    Then status 302
    And match karate.response.header('location') contains 'error=cancelled'
    # the same state again
    Given path 'callback', 'youtube'
    And param code = 'ok'
    And param state = started.state
    And header Cookie = 'oauth_state=' + started.state
    When method get
    Then status 302
    And match karate.response.header('location') contains 'error=expired'
    # no cookie, a different cookie, no state
    * def second = call read('connect.feature') { platform: 'YOUTUBE' }
    Given path 'callback', 'youtube'
    And param code = 'ok'
    And param state = second.state
    When method get
    Then match karate.response.header('location') contains 'error=expired'
    Given path 'callback', 'youtube'
    And param code = 'ok'
    And param state = second.state
    And header Cookie = 'oauth_state=other'
    When method get
    Then match karate.response.header('location') contains 'error=expired'
    Given path 'callback', 'youtube'
    And param code = 'ok'
    When method get
    Then match karate.response.header('location') contains 'error=expired'

  Scenario: unregistered and disabled platforms
    Given path 'api', 'platforms', 'youtube', 'connect'
    And headers auth
    And request ''
    When method post
    Then status 404
    * def created = call read('register.feature') { platform: 'YOUTUBE' }
    * def started = call read('connect.feature') { platform: 'YOUTUBE' }
    Given path 'api', 'platforms', 'youtube', 'status'
    And headers auth
    And request { enabled: false, message: 'Back soon' }
    When method put
    Then status 200
    Given path 'api', 'platforms', 'youtube', 'connect'
    And headers auth
    And request ''
    When method post
    Then status 503
    And match response.detail == 'Back soon'
    Given path 'callback', 'youtube'
    And param code = 'ok'
    And param state = started.state
    And header Cookie = 'oauth_state=' + started.state
    When method get
    Then status 302
    And match karate.response.header('location') contains 'error=unavailable'

  Scenario: a token past its expiry without a refresh token
    * call read('register.feature') { platform: 'LINKEDIN' }
    * call read('sign-in.feature') { platform: 'LINKEDIN', code: 'short' }
    * java.lang.Thread.sleep(2000)
    Given path 'api', 'accounts'
    And headers auth
    When method get
    Then status 200
    And match response[0].status == 'EXPIRED'
    * call read('reset.feature')
