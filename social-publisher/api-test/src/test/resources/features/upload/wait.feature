@ignore
Feature: wait until an upload is finished

  Scenario:
    * def waitCount = karate.get('waitCount', 120)
    * configure retry = { count: '#(waitCount)', interval: 500 }
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'uploads', uploadId
    And headers auth
    And retry until response.status == 'PUBLISHED' || response.status == 'FAILED'
    When method get
    Then status 200
    * def upload = response
