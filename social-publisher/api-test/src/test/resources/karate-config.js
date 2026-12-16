function fn() {
  var apiKey = karate.properties['apiKey'];
  karate.configure('followRedirects', false);
  return {
    baseUrl: karate.properties['baseUrl'],
    auth: { 'X-API-Key': apiKey },
    configs: {
      YOUTUBE: { client_id: 'yt-id', client_secret: 'yt-secret', scope: 'https://www.googleapis.com/auth/youtube.force-ssl' },
      LINKEDIN: { client_id: 'li-id', client_secret: 'li-secret', scope: 'openid profile w_member_social', 'Linkedin-Version': '202611', 'X-Restli-Protocol-Version': '2.0.0' },
      INSTAGRAM: { client_id: 'ig-id', client_secret: 'ig-secret', config_id: '123', api_version: 'v27.0' }
    }
  };
}
