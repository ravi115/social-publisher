@ignore
Feature: the upload session the mock gave YouTube's first start call

  Scenario:
    Given url mockUrl + '/mock/calls'
    And param platform = 'youtube'
    And param call = 'upload_start'
    When method get
    Then status 200
    * def id = response.calls[0].fields.upload_id
