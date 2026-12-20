Feature: retries by the worker (the QA timers are 1 s, the real ones 10 s, 30 s, 90 s, 4.5 min, 13.5 min)

  Background:
    * url baseUrl
    * def connected = call read('classpath:features/upload/connected.feature') { platform: 'INSTAGRAM' }
    * def accountId = connected.accountId
    * def calls =
      """
      function(call) {
        var r = karate.call('classpath:features/upload/calls.feature', { platform: 'instagram', call: call });
        return r.calls;
      }
      """
    * def fault = function(body) { karate.call('classpath:features/upload/fault.feature', { body: body }) }

  Scenario: a 5xx twice, then success: retried after the delay, the post is made once
    * fault({ platform: 'instagram', call: 'create_container', kind: 'fail', status: 503, message: 'try later', nth: 1, times: 2 })
    * def done = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)' }
    * match done.upload.status == 'PUBLISHED'
    * match done.upload.error == null
    * def made = calls('create_container')
    * match made == '#[3]'
    * match made[0].status == 503
    * match made[1].status == 503
    * match made[2].status == 200
    # each try waited for its delay (1 s here), none was repeated at once
    * assert made[1].at - made[0].at >= 900
    * assert made[2].at - made[1].at >= 900
    * match calls('media_publish') == '#[1]'
    Given url mockUrl + '/mock/objects'
    When method get
    Then status 200
    And match response.instagram.media == '#[1]'

  Scenario: the platform never answers a step, it is retried and succeeds, the post is made once
    * fault({ platform: 'instagram', call: 'create_container', kind: 'timeout', nth: 1 })
    # the API call times out after 60 s without an answer
    * def done = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)', waitCount: 400 }
    * match done.upload.status == 'PUBLISHED'
    * match calls('media_publish') == '#[1]'
    * match calls('create_container') == '#[2]'
    Given url mockUrl + '/mock/objects'
    When method get
    Then status 200
    And match response.instagram.media == '#[1]'

  Scenario: a 5xx on every try is FAILED after the sixth failure
    * fault({ platform: 'instagram', call: 'create_container', kind: 'fail', status: 502, message: 'bad gateway', nth: 0 })
    * def done = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)' }
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == '#regex (PLATFORM|NETWORK)'
    * match calls('create_container') == '#[6]'
    * match calls('media_publish') == '#[0]'

  Scenario Outline: a 4xx on the <call> step is FAILED at once, the call is made once
    * fault({ platform: 'instagram', call: '<call>', kind: 'fail', status: 400, message: 'refused', nth: 0 })
    * def done = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)' }
    * match done.upload.status == 'FAILED'
    * match done.upload.error.source == 'PLATFORM'
    * match done.upload.error.status == 400
    * match calls('<call>') == '#[1]'

    Examples:
      | call             |
      | create_container |
      | container_status |
      | media_publish    |

  Scenario: a first attempt on a dropped connection is not retried by the client, the worker retries it later
    * fault({ platform: 'instagram', call: 'create_container', kind: 'drop', nth: 1 })
    * def done = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)' }
    * match done.upload.status == 'PUBLISHED'
    * def made = calls('create_container')
    # an automatic retry by the HTTP client would be a second call at once; the worker's is after its delay
    * match made == '#[2]'
    * assert made[1].at - made[0].at >= 900
    * match calls('media_publish') == '#[1]'

  Scenario: the mock closes the connection after answering, the next call is made on a new one
    * fault({ platform: 'instagram', call: 'create_container', kind: 'close-after', nth: 0 })
    * def first = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)', caption: 'one' }
    * match first.upload.status == 'PUBLISHED'
    * java.lang.Thread.sleep(3000)
    * def second = call read('classpath:features/upload/reel.feature') { accountId: '#(accountId)', caption: 'two' }
    * match second.upload.status == 'PUBLISHED'
    * match each calls('create_container') contains { status: 200 }
    * match calls('create_container') == '#[2]'
