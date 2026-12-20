@ignore
Feature: send one Instagram reel and wait for it (set caption to tell the uploads apart)

  Scenario:
    * def text = karate.get('caption', 'a reel')
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'instagram', 'reels'
    And headers auth
    And request { video_url: 'https://files.test/reel.mp4', caption: '#(text)' }
    When method post
    Then status 202
    * def uploadId = response.upload_id
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(uploadId)', waitCount: '#(karate.get("waitCount", 120))' }
    * def upload = done.upload
