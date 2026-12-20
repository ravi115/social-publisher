@ignore
Feature: send one Instagram upload of any type and wait for it

  Scenario:
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'instagram', path
    And headers auth
    And request body
    When method post
    Then status 202
    * def uploadId = response.upload_id
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(uploadId)' }
    * def upload = done.upload
