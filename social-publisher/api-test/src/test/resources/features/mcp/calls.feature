Feature: the tools call the same services as the REST API, with the same answers and errors

  Background:
    * url baseUrl
    * def H = call read('classpath:features/mcp/helpers.js')
    * def file = function(name, size) { return mockUrlForApp + '/files/range/' + name + '?size=' + size }
    * def mockCalls = function(platform, call) { return karate.call('classpath:features/upload/calls.feature', { platform: platform, call: call }).calls; }
    * def restGet = function(path) { return karate.call('classpath:features/mcp/rest.feature', { path: path }).body; }

  Scenario: list_accounts shows the connected account, with no token
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def r = H.callTool('list_accounts', {})
    * match r.isError == false
    * match r.data == '#[1]'
    * match r.data[0] contains { id: '#(connected.accountId)', platform: 'INSTAGRAM', status: 'CONNECTED' }
    * match karate.toString(r.data) !contains 'access_token'
    * match karate.toString(r.data) !contains 'refresh_token'
    * match r.data == restGet('api/accounts')
    * match H.callTool('list_accounts', { platform: 'YOUTUBE' }).data == []
    * match H.callTool('list_accounts', { platform: 'TIKTOK' }).isError == true

  Scenario: an Instagram reel through the tool is the same upload as through REST, and extra adds a field without replacing one
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    * def posted = H.callTool('instagram_post_reel', { account_id: '#(accountId)', video_url: 'https://files.test/reel.mp4', caption: 'From MCP #tag', extra: { audio_name: 'Mine', caption: 'ignored' } })
    * match posted.isError == false
    * match posted.data == { upload_id: '#uuid', status: 'ACCEPTED' }
    * def done = H.waitUpload(accountId, posted.data.upload_id)
    * match done.status == 'PUBLISHED'
    * match done.permalink contains 'instagram.com/reel/'
    * match done == restGet('api/accounts/' + accountId + '/uploads/' + posted.data.upload_id)
    * def sent = mockCalls('instagram', 'create_container')
    * match sent == '#[1]'
    * match sent[0].fields.body contains { video_url: 'https://files.test/reel.mp4', caption: 'From MCP #tag', audio_name: 'Mine', media_type: 'REELS' }
    * match sent[0].fields.body.extra == '#notpresent'
    * match mockCalls('instagram', 'media_publish') == '#[1]'
    * def page = H.callTool('list_uploads', { account_id: '#(accountId)' })
    * match page.data.total == 1
    * match page.data == restGet('api/accounts/' + accountId + '/uploads?page=0&size=50')
    * match H.callTool('list_uploads', { account_id: '#(accountId)', status: 'FAILED' }).data.total == 0
    * match H.callTool('list_uploads', { account_id: '#(accountId)', platform: 'instagram', post_type: 'reel' }).data.total == 1

  Scenario: an Instagram image, a story and a carousel are accepted and published
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    * def image = H.callTool('instagram_post_image', { account_id: '#(accountId)', image_url: 'https://files.test/a.jpg', caption: 'Pic', alt_text: 'A picture' })
    * match H.waitUpload(accountId, image.data.upload_id).status == 'PUBLISHED'
    * def story = H.callTool('instagram_post_story', { account_id: '#(accountId)', image_url: 'https://files.test/a.jpg' })
    * match H.waitUpload(accountId, story.data.upload_id).status == 'PUBLISHED'
    * def carousel = H.callTool('instagram_post_carousel', { account_id: '#(accountId)', caption: 'Two', items: [ { image_url: 'https://files.test/a.jpg' }, { image_url: 'https://files.test/b.jpg' } ] })
    * match H.waitUpload(accountId, carousel.data.upload_id).status == 'PUBLISHED'
    * match H.callTool('list_uploads', { account_id: '#(accountId)' }).data.total == 3

  Scenario: Instagram posts are listed and read, and a refusal comes back as the platform's own error
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    Given url mockUrl + '/mock/seed'
    And request { platform: 'instagram', count: 5, ig_user_id: '1001' }
    When method post
    Then status 200
    * url baseUrl
    * def list = H.callTool('instagram_list_posts', { account_id: '#(accountId)', limit: 3 })
    * match list.isError == false
    * match list.data.data == '#[3]'
    * def id = list.data.data[0].id
    * def one = H.callTool('instagram_get_post', { account_id: '#(accountId)', post_id: '#(id)' })
    * match one.data contains { id: '#(id)', permalink: '#string' }
    * match one.data == restGet('api/accounts/' + accountId + '/instagram/posts/' + id)
    * def missing = H.callTool('instagram_get_post', { account_id: '#(accountId)', post_id: 'does-not-exist' })
    * match missing.isError == true
    * match missing.data contains { status: 400, source: 'PLATFORM', platform_status: 400 }
    * match missing.data.detail contains 'does not exist'

  Scenario Outline: a wrong argument is the REST 400, and nothing is saved
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    * def args = <args>
    * def r = H.callTool('<tool>', args)
    * match r.isError == true
    * match r.data.status == <status>
    * match r.data.detail contains "<detail>"
    * match H.callTool('list_uploads', { account_id: '#(accountId)' }).data.total == 0

    Examples:
      | tool                 | args                                                  | status | detail                       |
      | instagram_post_reel  | { account_id: '#(accountId)' }                        | 400    | video_url                    |
      | instagram_post_reel  | { video_url: 'https://files.test/reel.mp4' }          | 400    | 'account_id' is required     |
      | instagram_post_reel  | { account_id: 'nope', video_url: 'https://x/v.mp4' }  | 400    | 'account_id' is not a valid  |
      | list_uploads         | { account_id: '#(accountId)', size: 500 }             | 400    | 'size' must be a whole number from 1 to 200 |
      | list_uploads         | { account_id: '#(accountId)', status: 'DONE' }        | 400    | 'status' must be one of      |
      | get_upload           | { account_id: '#(accountId)', upload_id: '33333333-3333-3333-3333-333333333333' } | 404 | not found |

  Scenario: an account of another platform is 400, a missing account is 404
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * call read('classpath:features/register.feature') { platform: 'INSTAGRAM' }
    * def r = H.callTool('instagram_post_reel', { account_id: '#(connected.accountId)', video_url: 'https://files.test/reel.mp4' })
    * match r.isError == true
    * match r.data.status == 400
    * def gone = H.callTool('youtube_get_video', { account_id: '33333333-3333-3333-3333-333333333333', video_id: 'x' })
    * match gone.isError == true
    * match gone.data.status == 404

  Scenario: an account that has expired is 409
    * call read('classpath:features/reset.feature')
    * call read('classpath:features/register.feature') { platform: 'LINKEDIN' }
    * call read('classpath:features/sign-in.feature') { platform: 'LINKEDIN', code: 'short' }
    * java.lang.Thread.sleep(2000)
    * def accountId = restGet('api/accounts')[0].id
    * def r = H.callTool('linkedin_post_text', { account_id: '#(accountId)', commentary: 'Hello' })
    * match r.isError == true
    * match r.data.status == 409
    * match H.callTool('list_accounts', {}).data[0].status == 'EXPIRED'
    * call read('classpath:features/reset.feature')

  Scenario: a YouTube video is uploaded in pieces, then listed, read, changed and deleted
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'YOUTUBE' }
    * def accountId = connected.accountId
    * def link = file('mcp.mp4', 5242880)
    * def posted = H.callTool('youtube_upload_video', { account_id: '#(accountId)', video_url: '#(link)', snippet: { title: 'Binary search', description: 'About', categoryId: '22' }, status: { privacyStatus: 'private' } })
    * match posted.isError == false
    * def done = H.waitUpload(accountId, posted.data.upload_id)
    * match done.status == 'PUBLISHED'
    * match done.permalink == 'https://www.youtube.com/watch?v=' + done.post_id
    * def start = mockCalls('youtube', 'upload_start')
    * match start == '#[1]'
    * match start[0].fields.body.snippet.title == 'Binary search'
    * match start[0].fields.body.video_url == '#notpresent'
    * match start[0].query contains 'notifySubscribers=true'
    Given url mockUrl + '/mock/seed'
    And request { platform: 'youtube', count: 12 }
    When method post
    Then status 200
    * url baseUrl
    * def list = H.callTool('youtube_list_videos', { account_id: '#(accountId)', maxResults: 5 })
    * match list.data.items == '#[5]'
    * match list.data.nextPageToken == '#string'
    * def videoId = list.data.items[0].snippet.resourceId.videoId
    * match H.callTool('youtube_list_videos', { account_id: '#(accountId)', maxResults: 99 }).data.status == 400
    * def one = H.callTool('youtube_get_video', { account_id: '#(accountId)', video_id: '#(videoId)' })
    * match one.data.snippet.title == '#string'
    * def changed = H.callTool('youtube_update_video', { account_id: '#(accountId)', video_id: '#(videoId)', snippet: { title: 'New title', categoryId: '22' } })
    * match changed.isError == false
    * match H.callTool('youtube_get_video', { account_id: '#(accountId)', video_id: '#(videoId)' }).data.snippet.title == 'New title'
    * def removed = H.callTool('youtube_delete_video', { account_id: '#(accountId)', video_id: '#(videoId)' })
    * match removed.data == { deleted: true }
    * def sentDelete = mockCalls('youtube', 'video_delete')
    * match sentDelete == '#[1]'
    * match sentDelete[0].fields.id == videoId
    * def again = H.callTool('youtube_delete_video', { account_id: '#(accountId)', video_id: '#(videoId)' })
    * match again.isError == true
    * match again.data contains { status: 404, source: 'PLATFORM', platform_status: 404 }
    * match again.data.detail contains 'not found'

  Scenario: LinkedIn text, images, poll and reshare are posted, and a post is read, changed and deleted
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'LINKEDIN' }
    * def accountId = connected.accountId
    * def base = { account_id: '#(accountId)', visibility: 'PUBLIC', distribution: { feedDistribution: 'MAIN_FEED' } }
    * def text = H.callTool('linkedin_post_text', karate.merge(base, { commentary: 'Hello LinkedIn' }))
    * def done = H.waitUpload(accountId, text.data.upload_id)
    * match done.status == 'PUBLISHED'
    * match done.post_id == '#regex urn:li:share:.+'
    * def sent = karate.call('classpath:features/linkedin/lastpost.feature').body
    * match sent contains { commentary: 'Hello LinkedIn', visibility: 'PUBLIC', lifecycleState: 'PUBLISHED' }
    * match sent.author == 'urn:li:person:li-ok'
    * def a = file('a.jpg', 3000)
    * def images = H.callTool('linkedin_post_images', karate.merge(base, { commentary: 'One', images: [ { image_url: '#(a)', altText: 'Alt' } ] }))
    * match H.waitUpload(accountId, images.data.upload_id).status == 'PUBLISHED'
    * def poll = H.callTool('linkedin_post_poll', karate.merge(base, { commentary: 'Vote', poll: { question: 'Which?', options: [ { text: 'A' }, { text: 'B' } ], settings: { duration: 'THREE_DAYS' } } }))
    * match H.waitUpload(accountId, poll.data.upload_id).status == 'PUBLISHED'
    * def reshare = H.callTool('linkedin_post_reshare', karate.merge(base, { commentary: 'Good', reshareContext: { parent: 'urn:li:share:123' } }))
    * match H.waitUpload(accountId, reshare.data.upload_id).status == 'PUBLISHED'
    * def urn = done.post_id
    * match H.callTool('linkedin_update_post', { account_id: '#(accountId)', post_id: '#(urn)', commentary: 'After' }).data == { updated: true }
    * match H.callTool('linkedin_get_post', { account_id: '#(accountId)', post_id: '#(urn)' }).data.commentary == 'After'
    * match H.callTool('linkedin_delete_post', { account_id: '#(accountId)', post_id: '#(urn)' }).data == { deleted: true }
    * match H.callTool('list_uploads', { account_id: '#(accountId)', post_type: 'IMAGE' }).data.total == 1

  Scenario: a post tool with a missing required field is the REST 400, on every platform
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'LINKEDIN' }
    * def accountId = connected.accountId
    * def doc = H.callTool('linkedin_post_document', { account_id: '#(accountId)', commentary: 'x' })
    * match doc.isError == true
    * match doc.data.status == 400
    * match H.callTool('linkedin_post_reshare', { account_id: '#(accountId)', commentary: 'x' }).data.status == 400
    * match H.callTool('list_uploads', { account_id: '#(accountId)' }).data.total == 0
