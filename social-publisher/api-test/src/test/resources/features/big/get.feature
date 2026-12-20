@ignore
Feature: one GET whose status is not checked (the caller reads responseStatus and response)

  Scenario:
    Given url address
    And headers karate.get('hdrs', {})
    When method get
    * def code = responseStatus
    * def body = response
