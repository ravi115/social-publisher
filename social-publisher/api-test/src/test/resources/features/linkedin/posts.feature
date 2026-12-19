Feature: LinkedIn posts

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'LINKEDIN' }
    * def accountId = connected.accountId
    * def file = function(name, size) { return mockUrlForApp + '/files/range/' + name + '?size=' + size }
    * def base = { visibility: 'PUBLIC', distribution: { feedDistribution: 'MAIN_FEED' } }
    * def post = function(path, body) { return karate.call('classpath:features/linkedin/post.feature', { accountId: accountId, path: path, body: body }) }
    * def lastPost =
      """
      function() {
        var r = karate.call('classpath:features/linkedin/lastpost.feature');
        return r.body;
      }
      """

  Scenario: a text post carries author and lifecycleState, nothing else added
    * def done = post('texts', karate.merge(base, { commentary: 'Hello LinkedIn' }))
    * match done.upload.status == 'PUBLISHED'
    * match done.upload.post_id == '#regex urn:li:share:.+'
    * match done.upload.permalink contains 'linkedin.com/feed/update/'
    * def sent = lastPost()
    * match sent contains { commentary: 'Hello LinkedIn', visibility: 'PUBLIC', lifecycleState: 'PUBLISHED' }
    * match sent.author == 'urn:li:person:li-ok'
    * match sent.content == '#notpresent'

  Scenario: one image goes in content.media, no link field is sent on
    * def link = file('a.jpg', 3000)
    * def done = post('images', karate.merge(base, { commentary: 'One', images: [ { image_url: '#(link)', altText: 'Alt' } ] }))
    * match done.upload.status == 'PUBLISHED'
    * def sent = lastPost()
    * match sent.content.media == { id: '#regex urn:li:image:.+', altText: 'Alt' }
    * match sent.images == '#notpresent'
    * match karate.toString(sent) !contains 'image_url'

  Scenario: several images go in content.multiImage in order
    * def a = file('a.jpg', 3000)
    * def b = file('b.jpg', 4000)
    * def done = post('images', karate.merge(base, { commentary: 'Two', images: [ { image_url: '#(a)', altText: 'A' }, { image_url: '#(b)', altText: 'B' } ] }))
    * match done.upload.status == 'PUBLISHED'
    * def sent = lastPost()
    * match sent.content.multiImage.images == '#[2]'
    * match sent.content.multiImage.images[0].altText == 'A'
    * match sent.content.multiImage.images[1].altText == 'B'

  Scenario: a document
    * def link = file('slides.pdf', 100000)
    * def done = post('documents', karate.merge(base, { commentary: 'Slides', document_url: '#(link)', title: 'Quarterly' }))
    * match done.upload.status == 'PUBLISHED'
    * def sent = lastPost()
    * match sent.content.media == { id: '#regex urn:li:document:.+', title: 'Quarterly' }

  Scenario: a video in parts, with a cover and captions, waits for AVAILABLE, one post, file intact
    * def link = file('v.mp4', 5242880)
    * def cover = file('c.jpg', 2000)
    * def captions = file('c.srt', 500)
    Given url mockUrl + '/mock/faults'
    And request { platform: 'linkedin', kind: 'processing', count: 2, final: 'AVAILABLE' }
    When method post
    Then status 200
    * def done = post('videos', karate.merge(base, { commentary: 'Video', video_url: '#(link)', title: 'My video', thumbnail_url: '#(cover)', captions_url: '#(captions)' }))
    * match done.upload.status == 'PUBLISHED'
    * def sent = lastPost()
    * match sent.content.media == { id: '#regex urn:li:video:.+', title: 'My video' }
    Given url mockUrl + '/mock/calls'
    And param platform = 'linkedin'
    And param call = 'finalize_video'
    When method get
    Then status 200
    And match response.matched == 1
    And match response.calls[0].fields.etags_ok == true
    Given url mockUrl + '/mock/received'
    And param video = sent.content.media.id
    When method get
    Then status 200
    * def expected = karate.call('classpath:features/upload/sha.feature', { name: 'v.mp4', size: 5242880 }).sha
    And match response.sha256 == expected
    * url baseUrl

  Scenario: a video that LinkedIn cannot process is FAILED and nothing is posted
    * def link = file('v.mp4', 3000)
    Given url mockUrl + '/mock/faults'
    And request { platform: 'linkedin', kind: 'processing', count: 1, final: 'PROCESSING_FAILED' }
    When method post
    Then status 200
    * def done = post('videos', karate.merge(base, { commentary: 'Bad', video_url: '#(link)' }))
    * match done.upload.status == 'FAILED'
    Given url mockUrl + '/mock/calls'
    And param platform = 'linkedin'
    And param call = 'post_create'
    When method get
    Then status 200
    And match response.matched == 0

  Scenario: an article, a poll and a reshare
    * def done = post('articles', karate.merge(base, { commentary: 'Read', article: { source: 'https://example.com/p', title: 'T', description: 'D' } }))
    * match done.upload.status == 'PUBLISHED'
    * match lastPost().content.article.source == 'https://example.com/p'
    * def done = post('polls', karate.merge(base, { commentary: 'Vote', poll: { question: 'Q?', options: [ { text: 'A' }, { text: 'B' } ], settings: { duration: 'THREE_DAYS' } } }))
    * match done.upload.status == 'PUBLISHED'
    * match lastPost().content.poll.question == 'Q?'
    * def done = post('reshares', karate.merge(base, { commentary: 'Good', reshareContext: { parent: 'urn:li:share:123' } }))
    * match done.upload.status == 'PUBLISHED'
    * match lastPost().reshareContext.parent == 'urn:li:share:123'

  Scenario: the publish call times out or fails with 5xx: never repeated, the upload says it was interrupted
    Given url mockUrl + '/mock/faults'
    And request { platform: 'linkedin', call: 'post_create', kind: 'fail', status: 503 }
    When method post
    Then status 200
    * def done = post('texts', karate.merge(base, { commentary: 'Maybe' }))
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'SERVICE'
    * match done.upload.error.detail contains 'interrupted while posting'
    * match done.upload.error.detail contains 'not sent again'
    Given url mockUrl + '/mock/calls'
    And param platform = 'linkedin'
    And param call = 'post_create'
    When method get
    Then status 200
    And match response.matched == 1

  Scenario: LinkedIn refuses the post with a 4xx: FAILED with its error
    Given url mockUrl + '/mock/faults'
    And request { platform: 'linkedin', call: 'post_create', kind: 'fail', status: 422, message: 'Duplicate post' }
    When method post
    Then status 200
    * def done = post('texts', karate.merge(base, { commentary: 'Dup' }))
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'PLATFORM'
    * match done.upload.error.status == 422

  Scenario Outline: a bad request is refused with 400 and the field named
    Given path 'api', 'accounts', accountId, 'linkedin', '<path>'
    And headers auth
    And request <body>
    When method post
    Then status 400
    And match response.detail contains '<field>'

    Examples:
      | path      | body                                  | field         |
      | texts     | { visibility: 'PUBLIC' }              | commentary    |
      | images    | { commentary: 'x', images: [] }       | images        |
      | videos    | { commentary: 'x' }                   | video_url     |
      | documents | { document_url: 'https://a.test/a.pdf' } | title      |
      | articles  | { commentary: 'x', article: {} }      | article       |
      | polls     | { commentary: 'x' }                   | poll          |
      | reshares  | { commentary: 'x' }                   | reshareContext |

  Scenario: change and delete a post
    * def done = post('texts', karate.merge(base, { commentary: 'Before' }))
    * def urn = done.upload.post_id
    Given url baseUrl
    And path 'api', 'accounts', accountId, 'linkedin', 'posts', urn
    And headers auth
    And request { commentary: 'After' }
    When method put
    Then status 204
    Given path 'api', 'accounts', accountId, 'linkedin', 'posts', urn
    And headers auth
    When method get
    Then status 200
    And match response.commentary == 'After'
    Given path 'api', 'accounts', accountId, 'linkedin', 'posts', urn
    And headers auth
    When method delete
    Then status 204
