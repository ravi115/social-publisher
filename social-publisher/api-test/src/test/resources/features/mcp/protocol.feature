Feature: the MCP endpoint: sign-in, protocol and the tools that are offered

  Background:
    * url baseUrl
    * def H = call read('classpath:features/mcp/helpers.js')
    * def rpc = function(body, endpoint, withKey, key) { var a = { body: body, endpoint: endpoint || 'mcp', withKey: withKey !== false }; if (key) a.key = key; return karate.call('classpath:features/mcp/rpc.feature', a); }
    * def listBody = { jsonrpc: '2.0', id: 1, method: 'tools/list' }
    * def registerAll =
      """
      function(platforms) {
        karate.call('classpath:features/reset.feature');
        for (var i = 0; i < platforms.length; i++) karate.call('classpath:features/register.feature', { platform: platforms[i] });
      }
      """
    * def toolNames = function(r) { return karate.map(r.answer.result.tools, function(t) { return t.name; }); }

  Scenario Outline: without the right key the endpoint is 401 before any tool runs
    * def r = rpc(listBody, '<endpoint>', <withKey>, '<key>')
    * match r.code == 401
    * match r.answer.status == 401

    Examples:
      | endpoint      | withKey | key   |
      | mcp           | false   |       |
      | mcp/instagram | false   |       |
      | mcp           | true    | wrong |
      | mcp/youtube   | true    | wrong |

  Scenario: initialize gives the server, the capabilities and the version the client asked for
    * def r = rpc({ jsonrpc: '2.0', id: 1, method: 'initialize', params: { protocolVersion: '2025-06-18', capabilities: {}, clientInfo: { name: 'test', version: '1' } } })
    * match r.code == 200
    * match r.answer.result.protocolVersion == '2025-06-18'
    * match r.answer.result.serverInfo.name == 'social-publisher'
    * match r.answer.result.capabilities.tools == { listChanged: false }
    * match r.answer.result.instructions contains 'list_accounts'

  Scenario: a notification is accepted with no body, and there is no stream or session
    * def r = rpc({ jsonrpc: '2.0', method: 'notifications/initialized' })
    * match r.code == 202
    Given url baseUrl + '/mcp'
    And headers auth
    When method get
    Then status 405
    And match responseHeaders['Allow'][0] == 'POST'
    Given url baseUrl + '/mcp'
    And headers auth
    When method delete
    Then status 405

  Scenario: ping answers, an unknown method is an error, broken JSON is a parse error
    * match rpc({ jsonrpc: '2.0', id: 4, method: 'ping' }).answer.result == {}
    * match rpc({ jsonrpc: '2.0', id: 5, method: 'resources/list' }).answer.error.code == -32601
    Given url baseUrl + '/mcp'
    And headers auth
    And header Content-Type = 'application/json'
    And request '{nope'
    When method post
    Then status 400
    And match response.error.code == -32700

  Scenario: with every platform registered there are 24 tools, each with its text, fields and hints
    * registerAll(['YOUTUBE', 'LINKEDIN', 'INSTAGRAM'])
    * def r = rpc(listBody)
    * match r.code == 200
    * match r.answer.result.tools == '#[24]'
    * match each r.answer.result.tools contains { name: '#regex [a-z_]+', description: '#string', inputSchema: '#object', annotations: '#object' }
    * match each karate.map(r.answer.result.tools, function(t) { return t.description.length > 20; }) == true
    * match each karate.map(r.answer.result.tools, function(t) { return t.inputSchema.type; }) == 'object'
    * def names = toolNames(r)
    * match names contains ['list_accounts', 'get_upload', 'list_uploads', 'instagram_post_reel', 'instagram_post_image', 'instagram_post_story', 'instagram_post_carousel', 'instagram_list_posts', 'instagram_get_post']
    * match names contains ['youtube_upload_video', 'youtube_list_videos', 'youtube_get_video', 'youtube_update_video', 'youtube_delete_video']
    * match names contains ['linkedin_post_text', 'linkedin_post_images', 'linkedin_post_video', 'linkedin_post_document', 'linkedin_post_article', 'linkedin_post_poll', 'linkedin_post_reshare', 'linkedin_get_post', 'linkedin_update_post', 'linkedin_delete_post']
    * def del = karate.filter(r.answer.result.tools, function(t) { return t.name.indexOf('_delete_') > 0; })
    * match del == '#[2]'
    * match each karate.map(del, function(t) { return t.annotations.destructiveHint && !t.annotations.readOnlyHint; }) == true
    * def reads = karate.filter(r.answer.result.tools, function(t) { return t.name.indexOf('_get_') > 0 || t.name.indexOf('_list_') > 0; })
    * match each karate.map(reads, function(t) { return t.annotations.readOnlyHint; }) == true

  Scenario: only the platforms that are registered have tools
    * registerAll(['YOUTUBE'])
    * def names = toolNames(rpc(listBody))
    * match names == '#[8]'
    * match names contains ['list_accounts', 'youtube_upload_video']
    * match names !contains 'instagram_post_reel'
    * registerAll([])
    * match toolNames(rpc(listBody)) == ['list_accounts', 'get_upload', 'list_uploads']

  Scenario: a disabled platform loses its tools and comes back when enabled
    * registerAll(['YOUTUBE', 'INSTAGRAM'])
    * match toolNames(rpc(listBody)) == '#[14]'
    Given url baseUrl
    And path 'api', 'platforms', 'INSTAGRAM', 'status'
    And headers auth
    And request { enabled: false, message: 'maintenance' }
    When method put
    Then status 200
    * match toolNames(rpc(listBody)) == '#[8]'
    Given url baseUrl
    And path 'api', 'platforms', 'INSTAGRAM', 'status'
    And headers auth
    And request { enabled: true }
    When method put
    Then status 200
    * match toolNames(rpc(listBody)) == '#[14]'

  Scenario Outline: the platform endpoint has the common tools and that platform's only
    * registerAll(['YOUTUBE', 'LINKEDIN', 'INSTAGRAM'])
    * def names = toolNames(rpc(listBody, 'mcp/<platform>'))
    * match names == '#[<count>]'
    * match names contains ['list_accounts', 'get_upload', 'list_uploads']
    * match karate.filter(names, function(n) { return n.indexOf('_') > 0 && n.indexOf('<platform>_') != 0 && ['list_accounts', 'get_upload', 'list_uploads'].indexOf(n) < 0; }) == []

    Examples:
      | platform  | count |
      | instagram | 9     |
      | youtube   | 8     |
      | linkedin  | 13    |

  Scenario: the platform endpoint takes any case, and an unknown or unregistered platform is 404
    * registerAll(['YOUTUBE'])
    * match rpc(listBody, 'mcp/YouTube').code == 200
    * match rpc(listBody, 'mcp/instagram').code == 404
    * match rpc(listBody, 'mcp/tiktok').code == 404

  Scenario: a tool that is not offered cannot be called, neither on the main nor on another platform's endpoint
    * registerAll(['YOUTUBE', 'INSTAGRAM'])
    * def call = { jsonrpc: '2.0', id: 1, method: 'tools/call', params: { name: 'instagram_get_post', arguments: { account_id: '11111111-1111-1111-1111-111111111111', post_id: 'x' } } }
    * match rpc(call, 'mcp/youtube').answer.error.code == -32602
    * registerAll(['YOUTUBE'])
    * match rpc(call).answer.error.code == -32602
    * match rpc(call).answer.error.message contains 'Unknown tool'
