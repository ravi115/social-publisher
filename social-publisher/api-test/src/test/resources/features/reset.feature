@ignore
Feature: remove every account and registration

  Scenario:
    * url baseUrl
    Given path 'api', 'accounts'
    And headers auth
    When method get
    Then status 200
    * def accounts = karate.map(response, function(a){ return { id: a.id } })
    * call read('remove.feature@account') accounts
    Given path 'api', 'platforms'
    And headers auth
    When method get
    Then status 200
    * def rows = karate.map(response, function(p){ return { platform: p.platform } })
    * call read('remove.feature@platform') rows
