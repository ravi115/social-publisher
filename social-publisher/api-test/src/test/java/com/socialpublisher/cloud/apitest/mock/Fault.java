package com.socialpublisher.cloud.apitest.mock;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One fault set by POST /mock/faults. It hits calls number nth to nth+times-1 of the named call
 * (nth 0: every call). The kinds container and processing are not about a call: they set how the
 * object created by that call (the Instagram container, the video) behaves when it is looked at; fetch makes the
 * Instagram container download its video_url as Instagram does (see InstagramMock).
 */
final class Fault {
    final int id;
    final String platform;
    final String call;
    final int nth;
    final int times;
    final String kind;
    final Map<String, Object> params;
    int hits;

    Fault(int id, String platform, String call, int nth, int times, String kind, Map<String, Object> params) {
        this.id = id;
        this.platform = platform;
        this.call = call;
        this.nth = nth;
        this.times = times;
        this.kind = kind;
        this.params = params;
    }

    boolean covers(int n) {
        return nth == 0 || (n >= nth && n < nth + times);
    }

    boolean attaches() {
        return kind.equals("container") || kind.equals("processing") || kind.equals("fetch");
    }

    int status() {
        return (int) Http.num(params.get("status"), 500);
    }

    Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("platform", platform);
        m.put("call", call);
        m.put("nth", nth);
        m.put("times", times);
        m.put("kind", kind);
        m.putAll(params);
        m.put("hits", hits);
        return m;
    }
}
