function fn() {
  // A tool call from a scenario: callTool('get_upload', { ... }) gives { isError, data, rpc }.
  return {
    callTool: function(tool, args, endpoint) {
      var r = karate.call('classpath:features/mcp/tool.feature', { tool: tool, args: args, endpoint: endpoint || 'mcp' });
      return { isError: r.isError, data: r.data, rpc: r.rpc };
    },
    // Waits until the upload is PUBLISHED or FAILED, asking through the get_upload tool.
    waitUpload: function(accountId, uploadId) {
      for (var i = 0; i < 120; i++) {
        var r = karate.call('classpath:features/mcp/tool.feature', { tool: 'get_upload', args: { account_id: accountId, upload_id: uploadId } });
        if (r.data && (r.data.status == 'PUBLISHED' || r.data.status == 'FAILED')) return r.data;
        java.lang.Thread.sleep(500);
      }
      karate.fail('the upload did not finish');
    }
  };
}
