@ignore
Feature: send one upload (path under the account, body) and return its id

  Scenario:
    Given url baseUrl + '/api/accounts/' + accountId + '/' + path.join('/')
    And headers auth
    And request body
    When method post
    Then status 202
    * def uploadId = response.upload_id
