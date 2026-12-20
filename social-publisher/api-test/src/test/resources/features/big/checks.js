function() {
  // Helpers shared by the big-file features: read the call log of one platform the way the checks need it.
  var C = {};
  C.of = function(calls, name) { return calls.filter(function(c) { return c.call == name; }); };
  // "bytes 0-1048575/1660962490" -> { first, last, total }
  C.range = function(cr) {
    var m = /bytes (\d+)-(\d+)\/(\d+)/.exec(cr);
    return m ? { first: parseInt(m[1]), last: parseInt(m[2]), total: parseInt(m[3]) } : null;
  };
  // the bytes the mock had at each sample while the upload was not finished; they never go down
  C.progress = function(samples, size) {
    var mid = samples.filter(function(s) { return s.status == 'PROCESSING' && s.bytes > 0 && s.bytes < size; });
    var down = 0;
    for (var i = 1; i < samples.length; i++) if (samples[i].bytes < samples[i - 1].bytes) down++;
    return { midSamples: mid.length, decreases: down, statuses: samples.map(function(s) { return s.status; }).filter(function(s, i, a) { return a.indexOf(s) == i; }) };
  };
  // YouTube: every piece's range, status and whether the call just before it (in time) was the status question
  C.youtubePieces = function(calls) {
    var out = [];
    for (var i = 0; i < calls.length; i++) {
      var c = calls[i];
      if (c.call != 'upload_piece') continue;
      var r = C.range(c.fields.content_range);
      out.push({ n: out.length, seq: c.seq, at: c.at, first: r.first, last: r.last, length: c.fields.length, status: c.status, fault: c.fault,
                 id: c.fields.upload_id, askedFirst: i > 0 && calls[i - 1].call == 'upload_status', kept: c.fields.kept_bytes });
    }
    return out;
  };
  // the next byte the status question just before a call said YouTube wanted
  C.askedBefore = function(calls, seq) {
    var prev = null;
    for (var i = 0; i < calls.length && calls[i].seq < seq; i++) if (calls[i].call == 'upload_status') prev = calls[i];
    return prev;
  };
  // LinkedIn: every part call in time order with its index and status
  C.linkedinParts = function(calls) {
    return C.of(calls, 'upload_part').map(function(c) { return { seq: c.seq, at: c.at, index: c.fields.part_index, status: c.status, fault: c.fault, length: c.fields.length }; });
  };
  C.mb = function(bytes, seconds) { return Math.round(bytes / 1048576 / seconds * 100) / 100; };
  return C;
}
