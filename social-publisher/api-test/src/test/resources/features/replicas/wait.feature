@ignore
Feature: wait until an upload is finished, reading it from the replica at url

  Scenario:
    * configure retry = { count: '#(waitCount)', interval: 500 }
    Given url url
    And path 'api', 'accounts', accountId, 'uploads', uploadId
    And headers auth
    And retry until responseStatus == 200 && (response.status == 'PUBLISHED' || response.status == 'FAILED')
    When method get
    Then status 200
    * def upload = response
