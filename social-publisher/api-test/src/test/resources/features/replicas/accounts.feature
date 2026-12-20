@ignore
Feature: a clean application and mock, the three platforms registered, and the accounts asked for
  Arguments: linkedin (how many LinkedIn accounts), instagram (true: two Instagram accounts), youtube (true: one channel).

  Scenario:
    * call read('classpath:features/reset.feature')
    * call read('classpath:mockcheck/reset.feature')
    * call read('classpath:features/register.feature') { platform: 'LINKEDIN' }
    * call read('classpath:features/register.feature') { platform: 'INSTAGRAM' }
    * call read('classpath:features/register.feature') { platform: 'YOUTUBE' }
    # each code is its own LinkedIn member (li-r1, li-r2, ...) with its own token
    * def n = karate.get('linkedin', 0)
    * eval for (var i = 1; i <= n; i++) karate.call('classpath:features/sign-in.feature', { platform: 'LINKEDIN', code: 'r' + i })
    * if (karate.get('instagram', false)) karate.call('classpath:features/sign-in.feature', { platform: 'INSTAGRAM', code: 'two' })
    * if (karate.get('youtube', false)) karate.call('classpath:features/sign-in.feature', { platform: 'YOUTUBE', code: 'ok' })
    Given url baseUrl
    And path 'api', 'accounts'
    And headers auth
    When method get
    Then status 200
    * def ids = function(p) { return karate.map(karate.filter(response, function(a) { return a.platform == p }), function(a) { return a.id }) }
    * def linkedinIds = ids('LINKEDIN')
    * def instagramIds = ids('INSTAGRAM')
    * def youtubeIds = ids('YOUTUBE')
    * match linkedinIds == '#[n]'
