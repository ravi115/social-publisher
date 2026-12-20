Feature: a large file read slowly is not cut

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * def accountId = connected.accountId

  Scenario: the host pauses between chunks, the whole file arrives and the SHA-256 matches
    # 6 MB in 1 MB chunks with 1.5 s between them: the transfer takes several seconds but no read is idle for long
    * def size = 6291456
    * def link = mockUrlForApp + '/files/range/slow.mp4?size=' + size + '&pauseMs=1500&chunk=1048576'
    Given path 'api', 'accounts', accountId, 'youtube', 'videos'
    And headers auth
    And request { video_url: '#(link)', snippet: { title: 'Slow', categoryId: '22' } }
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)', waitCount: 240 }
    * match done.upload.status == 'PUBLISHED'
    * def sessionId = call read('classpath:features/upload/session.feature')
    * def expected = call read('classpath:features/upload/sha.feature') { name: 'slow.mp4', size: '#(size)' }
    Given url mockUrl + '/mock/received'
    And param upload = sessionId.id
    When method get
    Then status 200
    And match response.complete == true
    And match response.bytes == size
    And match response.sha256 == expected.sha
    * url baseUrl
