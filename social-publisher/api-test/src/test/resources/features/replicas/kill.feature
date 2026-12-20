@replicas
Feature: a replica killed in the middle of a step; another one carries on, nothing is made twice

  Background:
    * call read('classpath:features/replicas/setup.feature')
    # Only replica 0 runs, the mock does the work of the call and holds the answer; replica 0 is killed, the others
    # are let go and the answer released. The upload is then read from replica 1.
    * def holdAndKill =
      """
      function(spec, send) {
        onlyOne(0);
        fault(spec);
        var sent = send(replicaUrls[0]);
        waitHeld();
        var killedAt = R.now();
        kill(0);
        unpauseAll();
        var released = release(spec.platform, spec.call);
        var upload = waitUpload(replicaUrls[1], sent.accountId, sent.uploadId, 240);
        return { upload: upload, killedAt: killedAt, released: released, uploadId: sent.uploadId };
      }
      """

  Scenario: killed in the middle of a file send: another resumes from the byte YouTube has; one video; SHA-256 matches
    * def acc = call read('classpath:features/replicas/accounts.feature') { youtube: true }
    * def id = acc.youtubeIds[0]
    * def size = 5242880
    * def body = { video_url: '#(file("kill-send.mp4", size))', snippet: { title: 'kill-send', categoryId: '22' } }
    * def out = holdAndKill({ platform: 'youtube', call: 'upload_piece', kind: 'complete-then-hold', nth: 2 }, function(url) { return post(url, id, 'youtube/videos', body) })
    * match out.upload.status == 'PUBLISHED'
    * def o = objects()
    * match o.youtube.videos == '#[1]'
    * match out.upload.post_id == o.youtube.videos[0].id
    * match count('youtube', 'upload_start') == 1
    # the next replica asked YouTube how much it had first, then sent only the three pieces that were missing
    * def later = after('youtube', out.killedAt)
    * match later[0].call == 'upload_status'
    * match count('youtube', 'upload_piece') == 5
    * def got = received(youtubeSession())
    * match got contains { complete: true, bytes: '#(size)' }
    * match got.sha256 == sha('kill-send.mp4', size)

  Scenario: killed after Instagram published (complete-then-hold): no second post; PUBLISHED with no post_id
    * def acc = call read('classpath:features/replicas/accounts.feature') { instagram: true }
    * def id = acc.instagramIds[0]
    * def body = { image_url: 'https://files.test/kill-ig.jpg', caption: 'kill-ig' }
    * def out = holdAndKill({ platform: 'instagram', call: 'media_publish', kind: 'complete-then-hold' }, function(url) { return post(url, id, 'instagram/images', body) })
    * match out.upload.status == 'PUBLISHED'
    * assert !out.upload.post_id
    * assert !out.upload.permalink
    * match count('instagram', 'media_publish') == 1
    * match objects().instagram.media == '#[1]'
    # the next replica asked the container instead of publishing again
    * match karate.filter(after('instagram', out.killedAt), function(c) { return c.call == 'container_status' }) == '#[_ > 0]'

  Scenario: killed after LinkedIn posted: FAILED with the interrupted message; one post
    * def acc = call read('classpath:features/replicas/accounts.feature') { linkedin: 1 }
    * def id = acc.linkedinIds[0]
    * def out = holdAndKill({ platform: 'linkedin', call: 'post_create', kind: 'complete-then-hold' }, function(url) { return post(url, id, 'linkedin/texts', { commentary: 'kill-li' }) })
    * match out.upload.status == 'FAILED'
    * match out.upload.error.source == 'SERVICE'
    * match out.upload.error.detail contains 'interrupted while posting'
    * match count('linkedin', 'post_create') == 1
    * match objects().linkedin.posts == '#[1]'

  Scenario: killed on YouTube's last piece: the next replica gets the same video back; one video
    * def acc = call read('classpath:features/replicas/accounts.feature') { youtube: true }
    * def id = acc.youtubeIds[0]
    * def size = 3145728
    * def body = { video_url: '#(file("kill-last.mp4", size))', snippet: { title: 'kill-last', categoryId: '22' } }
    * def out = holdAndKill({ platform: 'youtube', call: 'upload_piece', kind: 'complete-then-hold', nth: 0, complete: true }, function(url) { return post(url, id, 'youtube/videos', body) })
    * match out.upload.status == 'PUBLISHED'
    * def o = objects()
    * match o.youtube.videos == '#[1]'
    * match out.upload.post_id == o.youtube.videos[0].id
    * match count('youtube', 'upload_start') == 1
    * match count('youtube', 'upload_piece') == 3
    # asked again, YouTube answers with the video it already made
    * match karate.filter(after('youtube', out.killedAt), function(c) { return c.call == 'upload_status' && c.fields.already_complete == true }) == '#[1]'
    * def got = received(youtubeSession())
    * match got.sha256 == sha('kill-last.mp4', size)

  Scenario: killed while holding a row: another replica takes it only after the hold ends
    * def acc = call read('classpath:features/replicas/accounts.feature') { instagram: true }
    * def id = acc.instagramIds[0]
    * def body = { image_url: 'https://files.test/kill-hold.jpg', caption: 'kill-hold' }
    * def out = holdAndKill({ platform: 'instagram', call: 'container_status', kind: 'complete-then-hold' }, function(url) { return post(url, id, 'instagram/images', body) })
    * match out.upload.status == 'PUBLISHED'
    * def later = after('instagram', out.killedAt)
    * def gap = later[0].at - out.killedAt
    * eval R.note('kill while holding: the next replica called ' + gap + ' ms after the kill (hold ' + 6000 + ' ms)')
    # the hold (lease 6 s, extended every 1 s) still had at least 5 s to run; 1 s allowed for clocks
    * assert gap >= 4000
    * assert gap < 20000
    * match count('instagram', 'create_container') == 1
    * match count('instagram', 'media_publish') == 1
    * match objects().instagram.media == '#[1]'
