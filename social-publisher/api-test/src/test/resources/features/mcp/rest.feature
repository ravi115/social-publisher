@ignore
Feature: a plain GET, as the REST API answers it

  # path (under the application) or full (a full address). Gives `body`.
  Scenario:
    * def address = karate.get('full') ? full : baseUrl + '/' + path
    Given url address
    And headers auth
    When method get
    Then status 200
    * def body = response
