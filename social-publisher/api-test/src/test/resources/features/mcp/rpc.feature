@ignore
Feature: one JSON-RPC message to an MCP endpoint

  # endpoint: 'mcp' or 'mcp/<platform>'; body: the message; withKey: false to send none; key: another key.
  Scenario:
    * def endpoint = karate.get('endpoint', 'mcp')
    * def withKey = karate.get('withKey', true)
    * def sentKey = karate.get('key', auth['X-API-Key'])
    * def hdrs = withKey ? { 'X-API-Key': '#(sentKey)' } : {}
    Given url baseUrl + '/' + endpoint
    And headers hdrs
    And header Content-Type = 'application/json'
    And header Accept = 'application/json, text/event-stream'
    And request body
    When method post
    * def code = responseStatus
    * def answer = response
