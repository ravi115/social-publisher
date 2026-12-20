package com.socialpublisher.cloud.apitest.mock;

import com.socialpublisher.cloud.apitest.mock.MockState.Call;
import com.socialpublisher.cloud.apitest.mock.MockState.Container;
import com.socialpublisher.cloud.apitest.mock.MockState.Instagram;
import com.socialpublisher.cloud.apitest.mock.MockState.Media;
import io.karatelabs.http.HttpRequest;
import io.karatelabs.http.HttpResponse;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Instagram (Graph API v27.0): containers, their status, publish, media, quota. See knowledgebase/curl/instagram.md. */
final class InstagramMock {
    static final int QUOTA = 50;
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ").withZone(ZoneOffset.UTC);
    private static final Set<String> MEDIA_FIELDS = Set.of("id", "caption", "media_type", "media_product_type", "permalink",
            "timestamp", "thumbnail_url", "media_url");

    private final MockState state;

    InstagramMock(MockState state) {
        this.state = state;
    }

    /** True for the sign-in paths, which the Karate feature answers. */
    static boolean isSignIn(String path) {
        return path.equals("/v27.0/debug_token") || path.startsWith("/v27.0/me/") || path.startsWith("/v27.0/oauth/");
    }

    HttpResponse handle(HttpRequest r, String path) {
        String[] seg = path.substring("/v27.0/".length()).split("/");
        String method = r.getMethod();
        if (seg.length == 2 && seg[1].equals("media") && method.equals("POST")) {
            return createContainer(r, seg[0]);
        }
        if (seg.length == 2 && seg[1].equals("media") && method.equals("GET")) {
            return listMedia(r, seg[0]);
        }
        if (seg.length == 2 && seg[1].equals("media_publish") && method.equals("POST")) {
            return publish(r, seg[0]);
        }
        if (seg.length == 2 && seg[1].equals("content_publishing_limit") && method.equals("GET")) {
            return limit(r, seg[0]);
        }
        if (seg.length == 1 && method.equals("GET")) {
            boolean isContainer;
            synchronized (state) {
                isContainer = state.instagram.containers.containsKey(seg[0]);
            }
            return isContainer ? containerStatus(r, seg[0]) : getMedia(r, seg[0]);
        }
        return Http.graphError(404, 100, "Unknown path " + path);
    }

    private HttpResponse unauthorized(HttpRequest r) {
        return Http.bearer(r) == null ? Http.graphError(400, 190, "Invalid OAuth access token: no bearer token") : null;
    }

    private HttpResponse createContainer(HttpRequest r, String userId) {
        Map<String, Object> body = Http.bodyMap(r);
        Call c = state.begin("instagram", "create_container", r);
        c.field("ig_user_id", userId).field("body", body);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = unauthorized(r);
        if (auth != null) {
            return c.after(auth);
        }
        String type = Http.str(body.get("media_type"));
        boolean resumable = "resumable".equals(Http.str(body.get("upload_type")));
        String problem = null;
        if ("REELS".equals(type) && body.get("video_url") == null && !resumable) {
            problem = "video_url";
        } else if ("CAROUSEL".equals(type) && body.get("children") == null) {
            problem = "children";
        } else if (type == null && body.get("image_url") == null) {
            problem = "image_url";
        } else if ("STORIES".equals(type) && (body.get("image_url") == null) == (body.get("video_url") == null) && !resumable) {
            problem = "image_url or video_url (exactly one)";
        } else if ("VIDEO".equals(type) && body.get("video_url") == null) {
            problem = "video_url";
        }
        if (problem != null) {
            return c.after(Http.graphError(400, 100, "Invalid parameter: " + problem + " is required"));
        }
        Fault attached = state.attached("instagram", "create_container", c.rec.n, "container");
        Fault fetch = state.attached("instagram", "create_container", c.rec.n, "fetch");
        Container k = new Container();
        synchronized (state) {
            Instagram ig = state.instagram;
            ig.ids++;
            k.id = "1790" + String.format("%012d", ig.ids);
            k.userId = userId;
            k.fields = body;
            if (attached != null) {
                k.inProgressLeft = (int) Http.num(attached.params.get("inProgress"), 0);
                k.finalStatus = Http.str(attached.params.getOrDefault("final", "FINISHED"));
                k.message = Http.str(attached.params.get("message"));
            }
            ig.containers.put(k.id, k);
        }
        c.field("container_id", k.id);
        String link = Http.str(body.get("video_url"));
        if (fetch != null && link != null) {
            k.fetching = true;
            k.notBefore = System.currentTimeMillis() + 1000L * Http.num(fetch.params.get("minSeconds"), 0);
            Thread.ofVirtual().name("ig-fetch-" + k.id).start(() -> VideoFetch.run(state, k, link, fetch.params));
        }
        return c.after(Http.json(200, Http.map("id", k.id)));
    }

    private HttpResponse containerStatus(HttpRequest r, String id) {
        Call c = state.begin("instagram", "container_status", r);
        c.field("container_id", id);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = unauthorized(r);
        if (auth != null) {
            return c.after(auth);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        synchronized (state) {
            Container k = state.instagram.containers.get(id);
            k.statusChecks++;
            String code;
            if (k.mediaId != null) {
                code = "PUBLISHED";
            } else if (k.fetching || System.currentTimeMillis() < k.notBefore) {
                code = "IN_PROGRESS";
            } else if (k.inProgressLeft > 0) {
                k.inProgressLeft--;
                code = "IN_PROGRESS";
            } else {
                code = k.finalStatus;
            }
            out.put("status_code", code);
            if (code.equals("ERROR")) {
                out.put("status", k.message != null ? k.message : "Error: Media upload has failed with error code 2207026");
            } else if (code.equals("EXPIRED")) {
                out.put("status", "Error: Media ID is not available");
            }
            out.put("id", id);
            c.field("status_code", code);
        }
        return c.after(Http.json(200, out));
    }

    private HttpResponse publish(HttpRequest r, String userId) {
        String creationId = Http.field(r, "creation_id");
        Call c = state.begin("instagram", "media_publish", r);
        c.field("ig_user_id", userId).field("creation_id", creationId);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = unauthorized(r);
        if (auth != null) {
            return c.after(auth);
        }
        HttpResponse answer;
        synchronized (state) {
            Container k = creationId == null ? null : state.instagram.containers.get(creationId);
            if (k == null) {
                answer = Http.graphError(400, 100, "Invalid parameter: creation_id");
            } else {
                k.publishCalls++;
                c.field("publish_calls_for_container", k.publishCalls);
                if (k.mediaId != null) {
                    answer = Http.graphError(400, 9007, "The media is already published (container " + k.id + ")");
                } else if (k.inProgressLeft > 0 || k.fetching) {
                    answer = Http.graphError(400, 9007, "The media is not ready for publishing, please wait for a moment");
                } else if (!k.finalStatus.equals("FINISHED")) {
                    answer = Http.graphError(400, 9007, "The media is not ready for publishing: " + k.finalStatus);
                } else {
                    Instagram ig = state.instagram;
                    ig.ids++;
                    Media m = new Media();
                    m.id = "1784" + String.format("%012d", ig.ids);
                    m.userId = k.userId;
                    m.containerId = k.id;
                    m.caption = Http.str(k.fields.get("caption"));
                    String type = Http.str(k.fields.get("media_type"));
                    m.mediaType = type == null ? "IMAGE" : switch (type) {
                        case "REELS" -> "VIDEO";
                        case "CAROUSEL" -> "CAROUSEL_ALBUM";
                        case "STORIES" -> k.fields.get("video_url") != null ? "VIDEO" : "IMAGE";
                        default -> type;
                    };
                    m.productType = type == null ? "FEED" : switch (type) {
                        case "REELS" -> "REELS";
                        case "STORIES" -> "STORY";
                        default -> "FEED";
                    };
                    String code = Long.toString(ig.ids * 7919L + 1_000_003L, 36);
                    m.permalink = "https://www.instagram.com/" + (m.productType.equals("REELS") ? "reel/" : "p/") + code + "/";
                    m.createdAt = System.currentTimeMillis();
                    m.timestamp = TS.format(Instant.ofEpochMilli(m.createdAt));
                    m.mediaUrl = Http.str(k.fields.get("video_url") != null ? k.fields.get("video_url") : k.fields.get("image_url"));
                    m.thumbnailUrl = "https://img.test/ig/" + m.id + ".jpg";
                    ig.media.add(m);
                    k.mediaId = m.id;
                    c.field("media_id", m.id);
                    answer = Http.json(200, Http.map("id", m.id));
                }
            }
        }
        return c.after(answer);
    }

    private HttpResponse getMedia(HttpRequest r, String id) {
        Call c = state.begin("instagram", "get_media", r);
        c.field("media_id", id);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = unauthorized(r);
        if (auth != null) {
            return c.after(auth);
        }
        HttpResponse answer = Http.graphError(400, 100, "Unsupported get request. Object with ID '" + id + "' does not exist");
        synchronized (state) {
            for (Media m : state.instagram.media) {
                if (m.id.equals(id)) {
                    answer = Http.json(200, view(m, Http.param(r, "fields")));
                }
            }
        }
        return c.after(answer);
    }

    private HttpResponse listMedia(HttpRequest r, String userId) {
        Call c = state.begin("instagram", "list_media", r);
        c.field("ig_user_id", userId).field("limit", Http.param(r, "limit")).field("after", Http.param(r, "after"));
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = unauthorized(r);
        if (auth != null) {
            return c.after(auth);
        }
        int limit = (int) Math.max(1, Math.min(100, Http.num(Http.param(r, "limit"), 25)));
        String after = Http.param(r, "after");
        int offset = after != null && after.startsWith("c") ? (int) Http.num(after.substring(1), 0) : 0;
        List<Object> data = new ArrayList<>();
        int total;
        synchronized (state) {
            List<Media> mine = new ArrayList<>();
            for (Media m : state.instagram.media) {
                if (m.userId.equals(userId)) {
                    mine.add(m);
                }
            }
            mine.sort((a, b) -> Long.compare(b.createdAt, a.createdAt) != 0 ? Long.compare(b.createdAt, a.createdAt) : b.id.compareTo(a.id));
            total = mine.size();
            for (int i = offset; i < Math.min(total, offset + limit); i++) {
                data.add(view(mine.get(i), Http.param(r, "fields")));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("data", data);
        if (!data.isEmpty()) {
            Map<String, Object> cursors = Http.map("before", "c" + offset, "after", "c" + (offset + data.size()));
            Map<String, Object> paging = Http.map("cursors", cursors);
            if (offset + data.size() < total) {
                paging.put("next", Http.base(r) + "/v27.0/" + userId + "/media?limit=" + limit + "&after=c" + (offset + data.size()));
            }
            out.put("paging", paging);
        }
        c.field("returned", data.size());
        return c.after(Http.json(200, out));
    }

    private HttpResponse limit(HttpRequest r, String userId) {
        Call c = state.begin("instagram", "publishing_limit", r);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = unauthorized(r);
        if (auth != null) {
            return c.after(auth);
        }
        int used = 0;
        long since = System.currentTimeMillis() - 86_400_000L;
        synchronized (state) {
            for (Media m : state.instagram.media) {
                if (m.userId.equals(userId) && m.createdAt >= since && m.containerId != null) {
                    used++;
                }
            }
        }
        Map<String, Object> entry = Http.map("quota_usage", used, "config", Http.map("quota_total", QUOTA, "quota_duration", 86400));
        return c.after(Http.json(200, Http.map("data", Http.list(entry))));
    }

    private static Map<String, Object> view(Media m, String fields) {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("id", m.id);
        all.put("caption", m.caption);
        all.put("media_type", m.mediaType);
        all.put("media_product_type", m.productType);
        all.put("permalink", m.permalink);
        all.put("timestamp", m.timestamp);
        all.put("thumbnail_url", m.thumbnailUrl);
        all.put("media_url", m.mediaUrl);
        if (fields == null || fields.isBlank()) {
            return Http.map("id", m.id);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", m.id);
        for (String f : fields.split(",")) {
            f = f.trim();
            if (MEDIA_FIELDS.contains(f) && all.get(f) != null) {
                out.put(f, all.get(f));
            }
        }
        return out;
    }

    /** Media made without a post call, for paging tests. */
    void seed(String userId, int count) {
        synchronized (state) {
            Instagram ig = state.instagram;
            long base = System.currentTimeMillis() - 3_600_000L * 24;
            for (int i = 0; i < count; i++) {
                ig.ids++;
                Media m = new Media();
                m.id = "1784" + String.format("%012d", ig.ids);
                m.userId = userId;
                m.caption = "seed post " + (i + 1);
                m.mediaType = i % 3 == 0 ? "VIDEO" : "IMAGE";
                m.productType = i % 3 == 0 ? "REELS" : "FEED";
                m.permalink = "https://www.instagram.com/p/seed" + ig.ids + "/";
                m.createdAt = base + i * 1000L;
                m.timestamp = TS.format(Instant.ofEpochMilli(m.createdAt));
                m.thumbnailUrl = "https://img.test/ig/" + m.id + ".jpg";
                m.mediaUrl = "https://img.test/ig/" + m.id + ".mp4";
                ig.media.add(m);
            }
        }
    }

    Map<String, Object> objects() {
        List<Object> containers = new ArrayList<>();
        List<Object> media = new ArrayList<>();
        synchronized (state) {
            state.instagram.containers.values().forEach(k -> containers.add(Http.map("id", k.id, "ig_user_id", k.userId,
                    "media_type", k.fields.get("media_type"), "status_checks", k.statusChecks, "publish_calls", k.publishCalls,
                    "media_id", k.mediaId, "fields", k.fields)));
            state.instagram.media.forEach(m -> media.add(Http.map("id", m.id, "ig_user_id", m.userId, "container_id", m.containerId,
                    "caption", m.caption, "media_type", m.mediaType, "media_product_type", m.productType, "permalink", m.permalink)));
        }
        return Http.map("containers", containers, "media", media);
    }
}
