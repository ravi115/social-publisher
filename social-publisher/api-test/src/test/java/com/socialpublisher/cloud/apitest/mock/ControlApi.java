package com.socialpublisher.cloud.apitest.mock;

import com.socialpublisher.cloud.apitest.mock.MockState.CallRecord;
import com.socialpublisher.cloud.apitest.mock.Uploads.Upload;
import io.karatelabs.http.HttpRequest;
import io.karatelabs.http.HttpResponse;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The /mock/... control API: call log, reset, faults, release, received bytes, seeding. */
final class ControlApi {
    private final MockState state;
    private final InstagramMock instagram;
    private final YouTubeMock youtube;
    private final LinkedInMock linkedin;

    ControlApi(MockState state, InstagramMock instagram, YouTubeMock youtube, LinkedInMock linkedin) {
        this.state = state;
        this.instagram = instagram;
        this.youtube = youtube;
        this.linkedin = linkedin;
    }

    HttpResponse handle(HttpRequest r, String path) {
        String m = r.getMethod();
        switch (path) {
            case "/mock/health" -> {
                return Http.json(200, Http.map("status", "UP"));
            }
            case "/mock/calls" -> {
                if (m.equals("GET")) {
                    return calls(r);
                }
            }
            case "/mock/reset" -> {
                if (m.equals("POST")) {
                    state.reset();
                    return Http.json(200, Http.map("reset", true));
                }
            }
            case "/mock/faults" -> {
                switch (m) {
                    case "POST" -> {
                        return addFaults(r);
                    }
                    case "GET" -> {
                        return Http.json(200, Http.map("faults", state.faults().stream().map(Fault::toMap).toList()));
                    }
                    case "DELETE" -> {
                        state.clearFaults();
                        return Http.json(200, Http.map("cleared", true));
                    }
                    default -> {
                    }
                }
            }
            case "/mock/release" -> {
                if (m.equals("POST")) {
                    Map<String, Object> body = Http.bodyMap(r);
                    int n = state.release(Http.str(body.get("platform")), Http.str(body.get("call")));
                    return Http.json(200, Http.map("released", n));
                }
            }
            case "/mock/received" -> {
                if (m.equals("GET")) {
                    return received(r);
                }
            }
            case "/mock/objects" -> {
                if (m.equals("GET")) {
                    return Http.json(200, Http.map("instagram", instagram.objects(), "youtube", youtube.objects(),
                            "linkedin", linkedin.objects()));
                }
            }
            case "/mock/seed" -> {
                if (m.equals("POST")) {
                    return seed(r);
                }
            }
            case "/mock/file-sha256" -> {
                String name = Http.param(r, "name");
                long size = Http.num(Http.param(r, "size"), -1);
                if (name == null || size < 0) {
                    return Http.bad(400, "name and size are required");
                }
                return Http.json(200, Http.map("name", name, "size", size, "sha256", Content.sha256(name, size)));
            }
            default -> {
            }
        }
        return Http.bad(404, "Unknown control path " + m + " " + path);
    }

    private HttpResponse calls(HttpRequest r) {
        String platform = Http.param(r, "platform");
        String call = Http.param(r, "call");
        int limit = (int) Http.num(Http.param(r, "limit"), 2000);
        int offset = (int) Http.num(Http.param(r, "offset"), 0);
        List<Object> out = new ArrayList<>();
        int matched = 0;
        for (CallRecord rec : state.calls()) {
            if ((platform == null || rec.platform.equals(platform)) && (call == null || rec.call.equals(call))) {
                if (matched >= offset && out.size() < limit) {
                    out.add(rec.toMap());
                }
                matched++;
            }
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("total", state.calls().size());
        body.put("matched", matched);
        body.put("held", state.heldCount());
        body.put("counts", state.counts());
        body.put("calls", out);
        return Http.json(200, body);
    }

    private HttpResponse addFaults(HttpRequest r) {
        Object parsed = Http.parse(r.getBodyString());
        List<Object> specs = parsed instanceof List<?> ? Http.asList(parsed) : Http.list(parsed);
        List<Object> created = new ArrayList<>();
        for (Object spec : specs) {
            Map<String, Object> f = new LinkedHashMap<>(Http.asMap(spec));
            String platform = Http.str(f.remove("platform"));
            String call = Http.str(f.remove("call"));
            String kind = Http.str(f.remove("kind"));
            int nth = (int) Http.num(f.remove("nth"), 1);
            int times = (int) Http.num(f.remove("times"), 1);
            if (platform == null || !MockState.CALLS.containsKey(platform)) {
                return Http.bad(400, "platform must be one of " + new java.util.TreeSet<>(MockState.CALLS.keySet()));
            }
            if (kind == null || !MockState.KINDS.contains(kind)) {
                return Http.bad(400, "kind must be one of " + new java.util.TreeSet<>(MockState.KINDS));
            }
            if (call == null) {
                call = switch (kind) {
                    case "container", "fetch" -> "create_container";
                    case "processing" -> platform.equals("youtube") ? "upload_start" : "init_video";
                    default -> null;
                };
            }
            if (call == null || !MockState.CALLS.get(platform).contains(call)) {
                return Http.bad(400, "call for " + platform + " must be one of " + MockState.names(platform));
            }
            if (nth < 0 || times < 1) {
                return Http.bad(400, "nth is 0 (every call) or 1 and up; times is 1 and up");
            }
            if ((kind.equals("container") || kind.equals("fetch")) && !platform.equals("instagram")
                    || kind.equals("processing") && platform.equals("instagram")) {
                return Http.bad(400, "container and fetch are for instagram; processing is for youtube and linkedin");
            }
            Fault made = state.addFault(platform, call, nth, times, kind, f);
            created.add(made.toMap());
        }
        return Http.json(200, Http.map("faults", created));
    }

    private HttpResponse received(HttpRequest r) {
        String upload = Http.param(r, "upload");
        String video = Http.param(r, "video");
        if (upload == null && video == null) {
            return Http.json(200, Http.map("uploads", state.uploads.all()));
        }
        String key = upload != null ? upload : video;
        int q = key.indexOf("upload_id=");
        if (q >= 0) {
            key = key.substring(q + "upload_id=".length());
            int amp = key.indexOf('&');
            key = amp < 0 ? key : key.substring(0, amp);
        } else if (key.contains("/li-upload/")) {
            key = key.substring(key.indexOf("/li-upload/") + "/li-upload/".length());
        }
        Upload u = state.uploads.get(key);
        if (u == null && video != null) {
            u = state.uploads.get("thumbnail-" + key);
        }
        if (u == null) {
            return Http.bad(404, "No upload " + key + ". GET /mock/received lists them.");
        }
        return Http.json(200, u.toMap());
    }

    private HttpResponse seed(HttpRequest r) {
        Map<String, Object> body = Http.bodyMap(r);
        String platform = Http.str(body.get("platform"));
        int count = (int) Http.num(body.get("count"), 0);
        if (count < 1 || count > 5000) {
            return Http.bad(400, "count must be 1 to 5000");
        }
        if ("instagram".equals(platform)) {
            instagram.seed(Http.str(body.getOrDefault("ig_user_id", "1001")), count);
        } else if ("youtube".equals(platform)) {
            youtube.seed(count);
        } else {
            return Http.bad(400, "platform must be instagram or youtube");
        }
        return Http.json(200, Http.map("seeded", count, "platform", platform));
    }

    static Set<String> paths() {
        return Set.of("/mock/calls", "/mock/reset", "/mock/faults", "/mock/release", "/mock/received", "/mock/objects", "/mock/seed",
                "/mock/file-sha256", "/mock/health");
    }
}
