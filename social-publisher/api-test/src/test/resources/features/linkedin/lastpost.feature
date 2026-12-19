@ignore
Feature: the body of the last post the mock received

  Scenario:
    Given url mockUrl + '/mock/calls'
    And param platform = 'linkedin'
    And param call = 'post_create'
    When method get
    Then status 200
    * def body = response.calls[response.calls.length - 1].fields.body
