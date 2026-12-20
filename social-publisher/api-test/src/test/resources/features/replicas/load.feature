@replicas
Feature: many uploads spread over the replicas, each post made exactly once

  Background:
    * call read('classpath:features/replicas/setup.feature')
    # One upload: LinkedIn text, Instagram image or YouTube video (5,000 bytes), sent to replica i % 3.
    * def item =
      """
      function(i, kind, accounts, tag) {
        var label = tag + '-' + i;
        var it = { url: replicaUrls[i % replicaUrls.length], account: accounts[i % accounts.length] };
        if (kind == 'linkedin') { it.path = 'linkedin/texts'; it.body = { commentary: label }; }
        if (kind == 'instagram') { it.path = 'instagram/images'; it.body = { image_url: 'https://files.test/' + label + '.jpg', caption: label }; }
        if (kind == 'youtube') { it.path = 'youtube/videos'; it.body = { video_url: file(label + '.mp4', 5000), snippet: { title: label, categoryId: '22' } }; }
        return it;
      }
      """
    * def build =
      """
      function(acc, linkedin, instagram, youtube, tag) {
        var items = [];
        var i = 0;
        for (var k = 0; k < linkedin; k++) items.push(item(i++, 'linkedin', acc.linkedinIds, tag));
        for (var k = 0; k < instagram; k++) items.push(item(i++, 'instagram', acc.instagramIds, tag));
        for (var k = 0; k < youtube; k++) items.push(item(i++, 'youtube', acc.youtubeIds, tag));
        return items;
      }
      """
    * def stepsNow = function() { return karate.map(replicaContainers, function(c) { return R.steps(c) }) }
    # Every LinkedIn post call takes 50 ms more, so two steps of one account at once would show as overlapping calls.
    * def run =
      """
      function(acc, linkedin, instagram, youtube, tag, seconds) {
        fault({ platform: 'linkedin', call: 'post_create', kind: 'slow', ms: 50, nth: 0 });
        var before = stepsNow();
        var items = build(acc, linkedin, instagram, youtube, tag);
        var started = R.now();
        var sent = R.send(items, apiKey, 100);
        var acceptedMs = R.now() - started;
        var all = [].concat(acc.linkedinIds, acc.instagramIds, acc.youtubeIds);
        var result = R.await(replicaUrls, all, items.length, apiKey, seconds);
        var after = stepsNow();
        var perReplica = [];
        for (var j = 0; j < after.length; j++) perReplica.push(after[j] - before[j]);
        return { sent: sent, result: result, acceptedMs: acceptedMs, totalMs: R.now() - started, perReplica: perReplica };
      }
      """
    * def check =
      """
      function(out, linkedin, instagram, youtube) {
        var o = objects();
        var posts = karate.map(o.linkedin.posts, function(p) { return p.body.commentary });
        var media = karate.map(o.instagram.media, function(m) { return m.caption });
        var videos = karate.map(o.youtube.videos, function(v) { return v.title });
        return {
          posts: posts.length, uniquePosts: unique(posts), postCalls: count('linkedin', 'post_create'),
          media: media.length, uniqueMedia: unique(media), publishCalls: count('instagram', 'media_publish'),
          videos: videos.length, uniqueVideos: unique(videos), startCalls: count('youtube', 'upload_start'),
          // the two Instagram test accounts share one token, so only LinkedIn and YouTube calls tell accounts apart
          overlaps: R.overlaps(karate.filter(mockCalls().calls, function(c) { return c.platform != 'instagram' }))
        };
      }
      """

  Scenario: 100 uploads sent at once to 3 replicas are all PUBLISHED, each post made once
    * def acc = call read('classpath:features/replicas/accounts.feature') { linkedin: 20, instagram: true, youtube: true }
    * def out = run(acc, 70, 20, 10, 'hundred', 300)
    * eval R.note('100 uploads: accepted in ' + out.acceptedMs + ' ms, all finished in ' + out.totalMs + ' ms; steps per replica ' + out.perReplica + '; ' + karate.toString(out.result.counts))
    * match each out.sent contains { status: 202, upload_id: '#uuid' }
    * match out.result.done == true
    * match out.result.counts == { PUBLISHED: 100 }
    * def seen = check(out, 70, 20, 10)
    * match seen contains { posts: 70, uniquePosts: 70, postCalls: 70, media: 20, uniqueMedia: 20, publishCalls: 20, videos: 10, uniqueVideos: 10, startCalls: 10 }
    * match seen.overlaps == []
    # every replica ran steps
    * match each out.perReplica == '#? _ > 0'

  Scenario: 1,000 uploads (a heavy day) are all PUBLISHED exactly once; the time is reported
    * def acc = call read('classpath:features/replicas/accounts.feature') { linkedin: 100, instagram: true, youtube: true }
    * def out = run(acc, 900, 60, 40, 'thousand', 900)
    * eval R.note('1,000 uploads: accepted in ' + out.acceptedMs + ' ms, all finished in ' + out.totalMs + ' ms; steps per replica ' + out.perReplica + '; ' + karate.toString(out.result.counts))
    * match each out.sent contains { status: 202, upload_id: '#uuid' }
    * match out.result.done == true
    * match out.result.counts == { PUBLISHED: 1000 }
    * def seen = check(out, 900, 60, 40)
    * match seen contains { posts: 900, uniquePosts: 900, postCalls: 900, media: 60, uniqueMedia: 60, publishCalls: 60, videos: 40, uniqueVideos: 40, startCalls: 40 }
    * match seen.overlaps == []
    * match each out.perReplica == '#? _ > 0'
