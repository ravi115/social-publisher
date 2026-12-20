@ignore
Feature: follow one upload to its end, sampling its status and the bytes the mock has, and time it

  # In: accountId, uploadId, platform (youtube, linkedin, instagram), maxMinutes. Out: upload, samples, seconds.
  Scenario:
    * def keyCall = { youtube: ['upload_start', 'upload_id'], linkedin: ['init_video', 'urn'], instagram: ['create_container', 'container_id'] }
    * def get = function(address, hdrs) { return karate.call('classpath:features/big/get.feature', { address: address, hdrs: hdrs || {} }) }
    * def follow =
      """
      function() {
        var started = java.lang.System.currentTimeMillis();
        var end = started + maxMinutes * 60000;
        var kc = keyCall[platform];
        var key = null;
        var samples = [];
        while (true) {
          var s = get(baseUrl + '/api/accounts/' + accountId + '/uploads/' + uploadId, auth).body;
          if (key == null) {
            var c = get(mockUrl + '/mock/calls?platform=' + platform + '&call=' + kc[0] + '&limit=1').body;
            if (c.calls.length > 0 && c.calls[0].fields[kc[1]]) key = c.calls[0].fields[kc[1]];
          }
          var bytes = 0;
          if (key != null) {
            var r = get(mockUrl + '/mock/received?upload=' + key);
            if (r.code == 200) bytes = r.body.bytes;
          }
          samples.push({ at: java.lang.System.currentTimeMillis() - started, status: s.status, bytes: bytes });
          if (s.status == 'PUBLISHED' || s.status == 'FAILED') return { upload: s, samples: samples, seconds: (java.lang.System.currentTimeMillis() - started) / 1000, key: key };
          if (java.lang.System.currentTimeMillis() > end) karate.fail('upload ' + uploadId + ' did not end in ' + maxMinutes + ' minutes; last ' + JSON.stringify(s));
          java.lang.Thread.sleep(3000);
        }
      }
      """
    * def result = follow()
    * def upload = result.upload
    * def samples = result.samples
    * def seconds = result.seconds
    * def key = result.key
    * karate.log('upload', uploadId, platform, upload.status, 'in', seconds, 's,', samples.length, 'samples')
