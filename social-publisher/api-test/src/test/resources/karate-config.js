function fn() {
  var apiKey = karate.properties['apiKey'];
  var baseUrl = karate.properties['baseUrl'];
  var replicaUrls = (karate.properties['replicaUrls'] || baseUrl || '').split(',').filter(function(u) { return u; });
  var containers = (karate.properties['replicaContainers'] || '').split(',').filter(function(n) { return n; });
  var filesPath = karate.properties['testFiles'];
  var files = filesPath ? karate.read('file:' + filesPath) : {};
  karate.configure('followRedirects', false);
  return {
    baseUrl: baseUrl,
    // Every replica of the QA run (one without --replicas), and the container name of each.
    replicaUrls: replicaUrls,
    replicaContainers: containers,
    // The mock, as the test runner reaches it: its control API (/mock/...) and its file host (/files/...).
    mockUrl: 'http://localhost:' + (karate.properties['mockPort'] || '9099'),
    // The same mock, as a replica container reaches it. Use this in a link the application will read.
    mockUrlForApp: 'http://host.docker.internal:' + (karate.properties['mockPort'] || '9099'),
    // LocalStack test files: { s3_endpoint, host_endpoint, bucket, chunk_mb, transfer_timeout_seconds,
    //   files: { '1kb': { name, size, sha256, url }, '5mb': ..., '40mb': ..., '100mb': ..., 'big': ... (only with BIG_FILE) } }
    testFiles: files,
    auth: { 'X-API-Key': apiKey },
    configs: {
      YOUTUBE: { client_id: 'yt-id', client_secret: 'yt-secret', scope: 'https://www.googleapis.com/auth/youtube.force-ssl' },
      LINKEDIN: { client_id: 'li-id', client_secret: 'li-secret', scope: 'openid profile w_member_social', 'Linkedin-Version': '202611', 'X-Restli-Protocol-Version': '2.0.0' },
      INSTAGRAM: { client_id: 'ig-id', client_secret: 'ig-secret', config_id: '123', api_version: 'v27.0' }
    }
  };
}
