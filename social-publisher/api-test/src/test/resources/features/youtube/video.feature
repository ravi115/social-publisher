Feature: YouTube video upload

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * def accountId = connected.accountId
    * def file = function(mode, name, size) { return mockUrlForApp + '/files/' + mode + '/' + name + '?size=' + size }
    * def sha = function(name, size) { var r = karate.call('classpath:features/upload/sha.feature', { name: name, size: size }); return r.sha }

  Scenario Outline: a video of <size> bytes through a <mode> host arrives whole, in pieces, as one video
    * def link = file('<mode>', 'v.mp4', <size>)
    Given path 'api', 'accounts', accountId, 'youtube', 'videos'
    And param notifySubscribers = false
    And headers auth
    And request { video_url: '#(link)', snippet: { title: 'Binary search', description: 'About', categoryId: '22' }, status: { privacyStatus: 'private' } }
    When method post
    Then status 202
    * def uploadId = response.upload_id
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(uploadId)' }
    * match done.upload.status == 'PUBLISHED'
    * match done.upload.post_id == '#string'
    * match done.upload.permalink == 'https://www.youtube.com/watch?v=' + done.upload.post_id

    Given url mockUrl + '/mock/calls'
    And param platform = 'youtube'
    And param call = 'upload_start'
    When method get
    Then status 200
    And match response.matched == 1
    And match response.calls[0].fields.body.snippet.title == 'Binary search'
    And match response.calls[0].fields.body.video_url == '#notpresent'
    And match response.calls[0].query contains 'notifySubscribers=false'

    * def sessionId = call read('classpath:features/upload/session.feature')
    Given url mockUrl + '/mock/received'
    And param upload = sessionId.id
    When method get
    Then status 200
    And match response.complete == true
    And match response.bytes == <size>
    And match response.sha256 == sha('v.mp4', <size>)
    * url baseUrl

    Examples:
      | mode     | size     |
      | range    | 5000     |
      | range    | 5242880 |
      | get-only | 5242880  |
      | no-range | 1572864  |

  Scenario: a link that gives no size is refused, nothing is sent to YouTube
    * def link = file('no-size', 'v.mp4', 5000)
    Given path 'api', 'accounts', accountId, 'youtube', 'videos'
    And headers auth
    And request { video_url: '#(link)' }
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)' }
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'SERVICE'
    * match done.upload.error.detail contains 'size'
    Given url mockUrl + '/mock/calls'
    And param platform = 'youtube'
    And param call = 'upload_start'
    When method get
    Then status 200
    And match response.matched == 0

  Scenario: the cover is set only after YouTube has processed the video
    * def link = file('range', 'v.mp4', 5000)
    * def cover = file('range', 'c.jpg', 2000)
    Given url mockUrl + '/mock/faults'
    And request { platform: 'youtube', kind: 'processing', count: 2, final: 'succeeded' }
    When method post
    Then status 200
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'youtube', 'videos'
    And headers auth
    And request { video_url: '#(link)', thumbnail_url: '#(cover)', snippet: { title: 'T', categoryId: '22' } }
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)' }
    * match done.upload.status == 'PUBLISHED'
    Given url mockUrl + '/mock/calls'
    And param platform = 'youtube'
    And param call = 'thumbnail_set'
    When method get
    Then status 200
    And match response.matched == 1
    And match response.calls[0].fields.processing_status_at_call == 'succeeded'

  Scenario: YouTube refuses the video with a 4xx, the call is made once
    * def link = file('range', 'v.mp4', 5000)
    Given url mockUrl + '/mock/faults'
    And request { platform: 'youtube', call: 'upload_start', kind: 'fail', status: 403, message: 'quotaExceeded' }
    When method post
    Then status 200
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'youtube', 'videos'
    And headers auth
    And request { video_url: '#(link)' }
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)' }
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'PLATFORM'
    * match done.upload.error.status == 403
    Given url mockUrl + '/mock/calls'
    And param platform = 'youtube'
    And param call = 'upload_start'
    When method get
    Then status 200
    And match response.matched == 1

  Scenario: a connection dropped in the middle of the file is resumed from the byte YouTube has
    * def link = file('range', 'v.mp4', 5242880)
    Given url mockUrl + '/mock/faults'
    And request { platform: 'youtube', call: 'upload_piece', kind: 'drop', nth: 1 }
    When method post
    Then status 200
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'youtube', 'videos'
    And headers auth
    And request { video_url: '#(link)', snippet: { title: 'T', categoryId: '22' } }
    When method post
    Then status 202
    * def done = call read('classpath:features/upload/wait.feature') { accountId: '#(accountId)', uploadId: '#(response.upload_id)' }
    * match done.upload.status == 'PUBLISHED'
    * def sessionId = call read('classpath:features/upload/session.feature')
    Given url mockUrl + '/mock/received'
    And param upload = sessionId.id
    When method get
    Then status 200
    And match response.sha256 == sha('v.mp4', 5242880)
    Given url mockUrl + '/mock/objects'
    When method get
    Then status 200
    And match response.youtube.videos == '#[1]'
    * url baseUrl

  Scenario: list, get, change and delete a video
    Given url mockUrl + '/mock/seed'
    And request { platform: 'youtube', count: 30 }
    When method post
    Then status 200
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'youtube', 'videos'
    And param maxResults = 10
    And headers auth
    When method get
    Then status 200
    And match response.items == '#[10]'
    And match response.nextPageToken == '#string'
    * def videoId = response.items[0].snippet.resourceId.videoId
    Given path 'api', 'accounts', accountId, 'youtube', 'videos', videoId
    And headers auth
    When method get
    Then status 200
    And match response.snippet.title == '#string'
    Given path 'api', 'accounts', accountId, 'youtube', 'videos', videoId
    And headers auth
    And request { snippet: { title: 'New title', categoryId: '22' } }
    When method put
    Then status 200
    Given path 'api', 'accounts', accountId, 'youtube', 'videos', videoId
    And headers auth
    When method delete
    Then status 204
    Given path 'api', 'accounts', accountId, 'uploads'
    And headers auth
    When method get
    Then status 200
    And match response.total == 0
