@ignore
Feature: call one tool and read the answer

  # tool, args; endpoint optional. Gives `isError`, `data` (the text content read as JSON) and `rpc` (the whole answer).
  Scenario:
    * def message = { jsonrpc: '2.0', id: 1, method: 'tools/call', params: { name: '#(tool)', arguments: '#(args)' } }
    * def r = call read('classpath:features/mcp/rpc.feature') { body: '#(message)', endpoint: '#(karate.get("endpoint", "mcp"))' }
    * def rpc = r.answer
    * def isError = rpc.result ? rpc.result.isError : null
    * def data = rpc.result ? karate.fromString(rpc.result.content[0].text) : null
