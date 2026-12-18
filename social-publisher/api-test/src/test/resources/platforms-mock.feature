Feature: fake YouTube, LinkedIn and Instagram
  The authorization code chooses the behaviour: bad, noperm, two, none (Instagram without an account), short, or anything else for success.

  Background:
    * def youtubeScope = 'https://www.googleapis.com/auth/youtube.force-ssl'
    * def bearer = function(){ var h = headerValue('Authorization'); return h ? h.substring(7) : '' }

  Scenario: methodIs('post') && paramValue('code') == 'bad'
    * def responseStatus = 400
    * def response = { error: 'invalid_grant' }

  Scenario: pathMatches('/token') && methodIs('post')
    * def code = paramValue('code')
    * def scope = code == 'noperm' ? 'openid' : youtubeScope
    * def response = { access_token: '#("tok-" + code)', refresh_token: 'refresh', expires_in: 3600, scope: '#(scope)' }

  Scenario: pathMatches('/oauth/v2/accessToken') && methodIs('post')
    * def code = paramValue('code')
    * def scope = code == 'noperm' ? 'openid' : 'openid,profile,w_member_social'
    * def seconds = code == 'short' ? 1 : 3600
    * def response = { access_token: '#("tok-" + code)', expires_in: '#(seconds)', scope: '#(scope)' }

  Scenario: pathMatches('/v27.0/oauth/access_token') && methodIs('post') && paramValue('grant_type') == 'fb_exchange_token'
    * def response = { access_token: '#(paramValue("fb_exchange_token"))', token_type: 'bearer', expires_in: 5184000 }

  Scenario: pathMatches('/v27.0/oauth/access_token') && methodIs('post')
    * def response = { access_token: '#("tok-" + paramValue("code"))' }

  Scenario: pathMatches('/youtube/v3/channels')
    * def response = { items: [ { id: 'UC1', snippet: { title: 'My channel', customUrl: '@mine', thumbnails: { default: { url: 'https://img.test/yt.png' } } } } ] }

  Scenario: pathMatches('/v2/userinfo')
    * def token = bearer()
    * def response = { sub: '#("li-" + token.substring(4))', name: 'Pat Example' }

  Scenario: pathMatches('/v27.0/debug_token')
    * def all = ['instagram_basic', 'instagram_content_publish', 'pages_show_list', 'pages_read_engagement']
    * def granted = paramValue('input_token') == 'tok-noperm' ? ['instagram_basic'] : all
    * def response = { data: { is_valid: true, scopes: '#(granted)' } }

  Scenario: pathMatches('/v27.0/me/accounts')
    * def one = { data: [ { id: 'p1', instagram_business_account: { id: '1001', username: 'first' } } ] }
    * def none = { data: [ { id: 'p1' } ] }
    * def twoFirst = { data: [ { id: 'p1', instagram_business_account: { id: '1001', username: 'first' } }, { id: 'p2' } ], paging: { cursors: { after: 'c2' }, next: 'https://next.invalid' } }
    * def twoSecond = { data: [ { id: 'p3', instagram_business_account: { id: '1002', username: 'second' } } ], paging: { cursors: { after: 'c3' } } }
    * def token = bearer()
    * def response = token == 'tok-none' ? none : token == 'tok-two' ? (paramValue('after') == 'c2' ? twoSecond : twoFirst) : one

  Scenario:
    * def responseStatus = 404
