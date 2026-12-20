@replicas
Feature: all replicas stopped with uploads waiting, then started

  Background:
    * call read('classpath:features/replicas/setup.feature')

  Scenario: every upload carries on and finishes after all replicas are started again
    * def acc = call read('classpath:features/replicas/accounts.feature') { linkedin: 3, instagram: true, youtube: true }
    # Instagram containers stay IN_PROGRESS a while and every YouTube piece is slow, so uploads are mid-way at the stop
    * eval fault({ platform: 'instagram', kind: 'container', inProgress: 3, final: 'FINISHED', nth: 0 })
    * eval fault({ platform: 'youtube', call: 'upload_piece', kind: 'slow', ms: 500, nth: 0 })
    * def size = 5242880
    * def items = []
    * eval for (var i = 0; i < 6; i++) items.push({ url: replicaUrls[i % 3], account: acc.linkedinIds[i % 3], path: 'linkedin/texts', body: { commentary: 'restart-li-' + i } })
    * eval for (var i = 0; i < 4; i++) items.push({ url: replicaUrls[i % 3], account: acc.instagramIds[i % 2], path: 'instagram/images', body: { image_url: 'https://files.test/r' + i + '.jpg', caption: 'restart-ig-' + i } })
    * eval for (var i = 0; i < 2; i++) items.push({ url: replicaUrls[i % 3], account: acc.youtubeIds[0], path: 'youtube/videos', body: { video_url: file('restart-' + i + '.mp4', size), snippet: { title: 'restart-yt-' + i, categoryId: '22' } } })
    * def sent = R.send(items, apiKey, 12)
    * match each sent contains { status: 202 }
    # wait until the first video is on its way, then stop every replica
    * eval for (var i = 0; i < 120 && count('youtube', 'upload_piece') < 1; i++) R.sleep(250)
    * eval R.docker('stop ' + replicaContainers.join(' '))
    * def o = objects()
    * def doneAtStop = o.linkedin.posts.length + o.instagram.media.length + karate.filter(o.youtube.videos, function(v) { return true }).length
    * def callsAtStop = mockCalls().total
    * eval R.note('all stopped: ' + doneAtStop + ' of 12 posts made at the stop')
    * assert doneAtStop < 12
    # nothing runs while every replica is down
    * eval R.sleep(3000)
    * match mockCalls().total == callsAtStop
    * eval R.docker('start ' + replicaContainers.join(' '))
    * eval for (var i = 0; i < replicaUrls.length; i++) R.healthy(replicaUrls[i], 180)
    * def all = []
    * eval karate.forEach(acc.linkedinIds, function(x) { all.push(x) })
    * eval karate.forEach(acc.instagramIds, function(x) { all.push(x) })
    * eval karate.forEach(acc.youtubeIds, function(x) { all.push(x) })
    * match all == '#[6]'
    * def result = R.await(replicaUrls, all, 12, apiKey, 300)
    * eval R.note('all stopped then started: ' + karate.toString(result.counts) + ' in ' + result.elapsed_ms + ' ms after the start')
    * match result.done == true
    # a LinkedIn post cut by the stop may end FAILED with the interrupted message (never sent twice); nothing else may fail
    * def interrupted = function(u) { return u.platform == 'LINKEDIN' && u.status == 'FAILED' && karate.toString(u.error).indexOf('interrupted while posting') >= 0 }
    * match karate.filter(result.not_published, function(u) { return !interrupted(u) }) == []
    * def o2 = objects()
    * def posts = karate.map(o2.linkedin.posts, function(p) { return p.body.commentary })
    * match unique(posts) == posts.length
    * assert posts.length >= 6 - result.not_published.length
    * def media = karate.map(o2.instagram.media, function(m) { return m.caption })
    * match media == '#[4]'
    * match unique(media) == 4
    * match o2.youtube.videos == '#[2]'
    * def sessions = karate.map(mockCalls('youtube', 'upload_start').calls, function(c) { return c.fields.upload_id })
    * match sessions == '#[2]'
    # which video starts first after the restart is not fixed: compare the two as a set
    * def got = []
    * eval got.push(received(sessions[0]).sha256)
    * eval got.push(received(sessions[1]).sha256)
    * def want = []
    * eval want.push(sha('restart-0.mp4', size))
    * eval want.push(sha('restart-1.mp4', size))
    * match got contains only want
