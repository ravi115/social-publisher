@ignore
Feature: what every replica case uses: docker on the replicas, the mock's state, waiting

  Scenario:
    * if (replicaContainers.length < 3) karate.fail('the replica cases need: run.sh postgres --replicas 3')
    * def R = Java.type('com.socialpublisher.cloud.apitest.Replicas')
    * def apiKey = auth['X-API-Key']
    # a case that failed half way may have left a replica paused or stopped
    * def restoreAll =
      """
      function() {
        for (var i = 0; i < replicaContainers.length; i++) R.restore(replicaContainers[i]);
        for (var i = 0; i < replicaUrls.length; i++) R.healthy(replicaUrls[i], 180);
      }
      """
    * eval restoreAll()
    # only replica i runs steps: the others are frozen (docker pause), so the one holding a row is known
    * def onlyOne = function(i) { for (var j = 0; j < replicaContainers.length; j++) if (j != i) R.docker('pause ' + replicaContainers[j]) }
    * def unpauseAll = function() { for (var j = 0; j < replicaContainers.length; j++) if (R.state(replicaContainers[j]) == 'paused') R.docker('unpause ' + replicaContainers[j]) }
    * def kill = function(i) { R.docker('kill ' + replicaContainers[i]) }
    * def mockCalls = function(platform, call) { var q = '/mock/calls?limit=100000' + (platform ? '&platform=' + platform : '') + (call ? '&call=' + call : ''); return R.mock(mockUrl + q) }
    * def count = function(platform, call) { return mockCalls(platform, call).matched }
    * def objects = function() { return R.mock(mockUrl + '/mock/objects') }
    * def fault = function(spec) { karate.call('classpath:features/replicas/fault.feature', { spec: spec }) }
    * def release = function(platform, call) { return karate.call('classpath:features/replicas/release.feature', { platform: platform, call: call }).released }
    * def waitHeld =
      """
      function() {
        for (var i = 0; i < 120; i++) { if (mockCalls().held >= 1) return true; R.sleep(500); }
        karate.fail('the mock never held a call');
      }
      """
    * def waitUpload =
      """
      function(url, accountId, uploadId, count) {
        return karate.call('classpath:features/replicas/wait.feature', { url: url, accountId: accountId, uploadId: uploadId, waitCount: count || 240 }).upload;
      }
      """
    * def file = function(name, size) { return mockUrlForApp + '/files/range/' + name + '?size=' + size }
    * def sha = function(name, size) { return karate.call('classpath:features/upload/sha.feature', { name: name, size: size }).sha }
    * def unique = function(list) { var seen = {}; var n = 0; for (var i = 0; i < list.length; i++) { if (!seen[list[i]]) { seen[list[i]] = true; n++ } } return n }
    * def post =
      """
      function(url, accountId, path, body) {
        var parts = path.split('/');
        var r = karate.call('classpath:features/replicas/post.feature', { url: url, accountId: accountId, p1: parts[0], p2: parts[1], body: body });
        return { accountId: accountId, uploadId: r.uploadId };
      }
      """
    * def after = function(platform, t) { return karate.filter(mockCalls(platform).calls, function(c) { return c.at > t }) }
    * def received = function(id) { return R.mock(mockUrl + '/mock/received?upload=' + id) }
    * def youtubeSession = function() { return mockCalls('youtube', 'upload_start').calls[0].fields.upload_id }
