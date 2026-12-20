@replicas
Feature: the uploads of one account run one step at a time, on whichever replica

  Background:
    * call read('classpath:features/replicas/setup.feature')

  Scenario: two uploads for the same account sent to two replicas run one step at a time, never two at once
    * def acc = call read('classpath:features/replicas/accounts.feature') { youtube: true }
    # slow answers make each step long, so two steps at once would overlap in the mock's call log
    * eval fault({ platform: 'youtube', call: 'upload_piece', kind: 'slow', ms: 300, nth: 0 })
    * eval fault({ platform: 'youtube', call: 'upload_status', kind: 'slow', ms: 200, nth: 0 })
    * def size = 3145728
    * def items = []
    * eval for (var i = 0; i < 2; i++) items.push({ url: replicaUrls[i], account: acc.youtubeIds[0], path: 'youtube/videos', body: { video_url: file('one-' + i + '.mp4', size), snippet: { title: 'one-' + i, categoryId: '22' } } })
    * def sent = R.send(items, apiKey, 2)
    * match each sent contains { status: 202 }
    * def result = R.await(replicaUrls, acc.youtubeIds, 2, apiKey, 300)
    * match result.counts == { PUBLISHED: 2 }
    * def calls = mockCalls('youtube').calls
    * match calls == '#[_ > 8]'
    * match R.overlaps(calls) == []
    * match objects().youtube.videos == '#[2]'
