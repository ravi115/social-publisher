@ignore
Feature: send one YouTube upload and wait for it

  Scenario:
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'youtube', path
    And headers auth
    And request body
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)' }
    * def upload = done.upload
