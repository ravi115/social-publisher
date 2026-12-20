@ignore
Feature: send one upload to the replica at url

  Scenario:
    Given url url
    And path 'api', 'accounts', accountId, p1, p2
    And headers auth
    And request body
    When method post
    Then status 202
    * def uploadId = response.upload_id
