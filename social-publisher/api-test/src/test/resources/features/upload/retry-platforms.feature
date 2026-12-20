Feature: the same retry and 4xx rules on YouTube and LinkedIn (QA timers are 1 s)

  Background:
    * url baseUrl
    * def file = function(name, size) { return mockUrlForApp + '/files/range/' + name + '?size=' + size }
    * def calls = function(platform, call) { return karate.call('classpath:features/upload/calls.feature', { platform: platform, call: call }).calls }
    * def fault = function(body) { karate.call('classpath:features/upload/fault.feature', { body: body }) }
    * def video =
      """
      function() {
        return karate.call('classpath:features/youtube/send.feature', {
          accountId: karate.get('yt').accountId, path: 'videos',
          body: { video_url: file('v.mp4', 3145728), snippet: { title: 'T', description: 'D', categoryId: '22' }, status: { privacyStatus: 'private' } } });
      }
      """
    * def image =
      """
      function() {
        return karate.call('classpath:features/linkedin/post.feature', {
          accountId: karate.get('li').accountId, path: 'images',
          body: { visibility: 'PUBLIC', distribution: { feedDistribution: 'MAIN_FEED' }, commentary: 'x', images: [ { image_url: file('i.jpg', 4096), altText: 'a' } ] } });
      }
      """

  Scenario: YouTube, a 5xx twice on the start, then success: retried after the delay, one video
    * def yt = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * fault({ platform: 'youtube', call: 'upload_start', kind: 'fail', status: 503, message: 'try later', nth: 1, times: 2 })
    * def done = video()
    * match done.upload.status == 'PUBLISHED'
    * def made = calls('youtube', 'upload_start')
    * match made == '#[3]'
    * assert made[1].at - made[0].at >= 900
    * assert made[2].at - made[1].at >= 900
    Given url mockUrl + '/mock/objects'
    When method get
    Then status 200
    And match response.youtube.videos == '#[1]'

  Scenario: YouTube, a 5xx on every try is FAILED after the sixth failure
    * def yt = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * fault({ platform: 'youtube', call: 'upload_start', kind: 'fail', status: 502, message: 'bad gateway', nth: 0 })
    * def done = video()
    * match done.upload.status == 'FAILED'
    * match calls('youtube', 'upload_start') == '#[6]'
    * match calls('youtube', 'upload_piece') == '#[0]'

  Scenario Outline: YouTube, a 4xx on <call> is FAILED at once, the call is made once
    * def yt = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * fault({ platform: 'youtube', call: '<call>', kind: 'fail', status: 400, message: 'refused', nth: 0 })
    * def done = video()
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'PLATFORM'
    * match done.upload.error.status == 400
    * match calls('youtube', '<call>') == '#[1]'

    Examples:
      | call         |
      | upload_start |
      | upload_piece |

  Scenario: LinkedIn, a 5xx twice on the image start, then success: retried, one post
    * def li = call read('classpath:features/upload/connected.feature') { platform: 'LINKEDIN' }
    * fault({ platform: 'linkedin', call: 'init_image', kind: 'fail', status: 503, message: 'try later', nth: 1, times: 2 })
    * def done = image()
    * match done.upload.status == 'PUBLISHED'
    * def made = calls('linkedin', 'init_image')
    * match made == '#[3]'
    * assert made[1].at - made[0].at >= 900
    * match calls('linkedin', 'post_create') == '#[1]'

  Scenario: LinkedIn, a 5xx on every try is FAILED after the sixth failure, no post is made
    * def li = call read('classpath:features/upload/connected.feature') { platform: 'LINKEDIN' }
    * fault({ platform: 'linkedin', call: 'init_image', kind: 'fail', status: 502, message: 'bad gateway', nth: 0 })
    * def done = image()
    * match done.upload.status == 'FAILED'
    * match calls('linkedin', 'init_image') == '#[6]'
    * match calls('linkedin', 'post_create') == '#[0]'

  Scenario Outline: LinkedIn, a 4xx on <call> is FAILED at once, the call is made once
    * def li = call read('classpath:features/upload/connected.feature') { platform: 'LINKEDIN' }
    * fault({ platform: 'linkedin', call: '<call>', kind: 'fail', status: 400, message: 'refused', nth: 0 })
    * def done = image()
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'PLATFORM'
    * match done.upload.error.status == 400
    * match calls('linkedin', '<call>') == '#[1]'

    Examples:
      | call        |
      | init_image  |
      | post_create |
