package com.socialpublisher.cloud.apitest.mock;

import com.socialpublisher.cloud.apitest.mock.MockState.Call;
import com.socialpublisher.cloud.apitest.mock.MockState.Session;
import com.socialpublisher.cloud.apitest.mock.MockState.Video;
import com.socialpublisher.cloud.apitest.mock.MockState.YouTube;
import com.socialpublisher.cloud.apitest.mock.Uploads.Upload;
import io.karatelabs.http.HttpRequest;
import io.karatelabs.http.HttpResponse;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** YouTube Data API v3: resumable upload, thumbnails, videos, uploads list. See knowledgebase/curl/youtube.md. */
final class YouTubeMock {
    static final long GRANULE = 256 * 1024;
    static final String CHANNEL = "UC1";
    static final String UPLOADS = "UU1";
    private static final Pattern RANGE = Pattern.compile("bytes\\s+(?:(\\d+)-(\\d+)|\\*)/(\\d+|\\*)");
    private static final Set<String> UPLOAD_PARTS = Set.of("snippet", "status", "recordingDetails", "localizations", "brandPartner",
            "paidProductPlacementDetails");

    private final MockState state;

    YouTubeMock(MockState state) {
        this.state = state;
    }

    boolean handles(String path, HttpRequest r) {
        if (path.startsWith("/upload/youtube/v3/")) {
            return true;
        }
        if (path.equals("/youtube/v3/channels")) {
            String part = Http.param(r, "part");
            return part != null && part.contains("contentDetails");
        }
        return path.equals("/youtube/v3/videos") || path.equals("/youtube/v3/playlistItems");
    }

    HttpResponse handle(HttpRequest r, String path) {
        String m = r.getMethod();
        switch (path) {
            case "/upload/youtube/v3/videos" -> {
                if (m.equals("POST")) {
                    return start(r);
                }
                if (m.equals("PUT")) {
                    return piece(r);
                }
            }
            case "/upload/youtube/v3/thumbnails/set" -> {
                if (m.equals("POST")) {
                    return thumbnail(r);
                }
            }
            case "/youtube/v3/channels" -> {
                return channels(r);
            }
            case "/youtube/v3/playlistItems" -> {
                return playlistItems(r);
            }
            case "/youtube/v3/videos" -> {
                switch (m) {
                    case "GET" -> {
                        return get(r);
                    }
                    case "PUT" -> {
                        return update(r);
                    }
                    case "DELETE" -> {
                        return delete(r);
                    }
                    default -> {
                    }
                }
            }
            default -> {
            }
        }
        return Http.bad(404, "Unknown path " + path);
    }

    private HttpResponse needAuth(HttpRequest r) {
        return Http.bearer(r) == null ? Http.json(401, Http.map("error", Http.map("code", 401, "message", "Login Required"))) : null;
    }

    // ---- upload ---------------------------------------------------------------------------------------------------

    private HttpResponse start(HttpRequest r) {
        Map<String, Object> body = Http.bodyMap(r);
        Call c = state.begin("youtube", "upload_start", r);
        c.field("body", body).field("part", Http.param(r, "part")).field("notifySubscribers", Http.param(r, "notifySubscribers"));
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = needAuth(r);
        if (auth != null) {
            return c.after(auth);
        }
        long size = Http.num(r.getHeader("X-Upload-Content-Length"), -1);
        String part = Http.param(r, "part");
        String problem = null;
        if (!"resumable".equals(Http.param(r, "uploadType"))) {
            problem = "uploadType=resumable is required";
        } else if (size <= 0) {
            problem = "X-Upload-Content-Length is required";
        } else if (body.containsKey("video_url") || body.containsKey("thumbnail_url")) {
            problem = "video_url and thumbnail_url must be removed before the request";
        } else if (part == null) {
            problem = "part is required";
        } else {
            List<String> parts = Arrays.asList(part.split(","));
            for (String key : body.keySet()) {
                if (!UPLOAD_PARTS.contains(key)) {
                    problem = "Unknown field " + key;
                } else if (!parts.contains(key)) {
                    problem = "The body has " + key + " but part does not name it";
                }
            }
            for (String p : parts) {
                if (!body.containsKey(p) && problem == null) {
                    problem = "part names " + p + " but the body has none";
                }
            }
        }
        if (problem != null) {
            return c.after(Http.bad(400, problem));
        }
        Fault processing = state.attached("youtube", "upload_start", c.rec.n, "processing");
        Session s = new Session();
        synchronized (state) {
            YouTube yt = state.youtube;
            yt.ids++;
            s.id = "yt-" + yt.ids;
            s.size = size;
            s.type = r.getHeader("X-Upload-Content-Type");
            s.metadata = body;
            s.part = part;
            if (processing != null) {
                s.processingCount = (int) Http.num(processing.params.get("count"), 0);
                s.processingFinal = Http.str(processing.params.getOrDefault("final", "succeeded"));
            }
            yt.sessions.put(s.id, s);
        }
        state.uploads.create(s.id, "youtube-video", null, size);
        c.field("upload_id", s.id).field("file_size", size).field("file_type", s.type);
        String location = Http.base(r) + "/upload/youtube/v3/videos?uploadType=resumable&upload_id=" + s.id;
        return c.after(Http.empty(200, "Location", location));
    }

    private HttpResponse piece(HttpRequest r) {
        String id = Http.param(r, "upload_id");
        Session s;
        synchronized (state) {
            s = id == null ? null : state.youtube.sessions.get(id);
        }
        byte[] data = r.getBody() == null ? new byte[0] : r.getBody();
        String cr = r.getHeader("Content-Range");
        Matcher mt = cr == null ? null : RANGE.matcher(cr);
        boolean statusQuery = cr != null && cr.contains("*/") && data.length == 0;
        boolean completes = s != null && !statusQuery && completesUpload(s, mt, data.length);
        Call c = state.begin("youtube", statusQuery ? "upload_status" : "upload_piece", r, Map.of("complete", completes));
        c.field("upload_id", id).field("content_range", cr).field("length", data.length);
        HttpResponse early = c.before(!statusQuery);
        if (early != null) {
            return early;
        }
        if (s == null) {
            return c.after(Http.bad(404, "Upload address not found or expired"));
        }
        Upload u = state.uploads.get(id);
        HttpResponse answer;
        synchronized (u) {
            answer = apply(s, u, c, cr, mt, data, statusQuery);
        }
        c.field("received", u.bytes);
        return c.after(answer);
    }

    /** The upload's state changes; runs under the upload's lock and never waits. */
    private HttpResponse apply(Session s, Upload u, Call c, String cr, Matcher mt, byte[] data, boolean statusQuery) {
        if (s.complete) {
            c.field("already_complete", true);
            return created(s);
        }
        if (statusQuery) {
            return progress(s, u);
        }
        long first;
        long last;
        if (cr == null) {
            first = 0;
            last = data.length - 1;
        } else if (!mt.matches() || mt.group(1) == null) {
            return Http.bad(400, "Content-Range with data must give the bytes: bytes first-last/total");
        } else {
            first = Long.parseLong(mt.group(1));
            last = Long.parseLong(mt.group(2));
            if (!mt.group(3).equals("*") && Long.parseLong(mt.group(3)) != s.size) {
                return Http.bad(400, "Content-Range total " + mt.group(3) + " differs from the size " + s.size);
            }
        }
        if (last - first + 1 != data.length) {
            return Http.bad(400, "Content-Range covers " + (last - first + 1) + " bytes, the body has " + data.length);
        }
        if (last >= s.size) {
            return Http.bad(400, "The piece goes past the end of the file");
        }
        if (last + 1 < s.size && data.length % GRANULE != 0) {
            return Http.bad(400, "A piece that is not the last must be a multiple of 256 KB");
        }
        if (first > u.bytes) {
            u.gaps++;
            return Http.bad(400, "Gap: the upload has " + u.bytes + " bytes, the piece starts at " + first);
        }
        int skip = (int) Math.min(u.bytes - first, data.length);
        int usable = data.length - skip;
        if (c.dropsAfterWork()) {
            long keep = Http.num(c.fault.params.get("keepBytes"), ((usable / 2) / GRANULE) * GRANULE);
            usable = (int) Math.max(0, Math.min(usable, (keep / GRANULE) * GRANULE));
            c.field("kept_bytes", usable);
        }
        u.overlapBytes += skip;
        if (skip > 0) {
            u.resends++;
        }
        if (usable > 0) {
            u.append(data, skip, usable);
        }
        u.pieces++;
        if (u.bytes == s.size) {
            synchronized (state) {
                finish(s, u);
                return created(s);
            }
        }
        return progress(s, u);
    }

    private boolean completesUpload(Session s, Matcher mt, int len) {
        if (mt == null) {
            return len == s.size;
        }
        return mt.matches() && mt.group(2) != null && Long.parseLong(mt.group(2)) + 1 == s.size;
    }

    private HttpResponse progress(Session s, Upload u) {
        if (u.bytes >= s.size) {
            return created(s);
        }
        return u.bytes == 0 ? Http.empty(308) : Http.empty(308, "Range", "bytes=0-" + (u.bytes - 1));
    }

    private void finish(Session s, Upload u) {
        u.complete = true;
        s.complete = true;
        YouTube yt = state.youtube;
        yt.ids++;
        Video v = new Video();
        v.id = "vid" + String.format("%08d", yt.ids);
        v.snippet = Http.asMap(s.metadata.get("snippet"));
        v.status = new LinkedHashMap<>(Http.asMap(s.metadata.get("status")));
        v.status.putIfAbsent("privacyStatus", "public");
        v.status.put("uploadStatus", "uploaded");
        v.recording = s.metadata.containsKey("recordingDetails") ? Http.asMap(s.metadata.get("recordingDetails")) : null;
        v.processingLeft = s.processingCount;
        v.processingFinal = s.processingFinal;
        v.publishedAt = Instant.now().toString();
        yt.videos.put(v.id, v);
        s.videoId = v.id;
    }

    private HttpResponse created(Session s) {
        Video v = state.youtube.videos.get(s.videoId);
        return Http.json(201, Http.map("kind", "youtube#video", "id", v.id, "snippet", v.snippet,
                "status", Http.map("uploadStatus", "uploaded", "privacyStatus", v.status.get("privacyStatus"))));
    }

    private HttpResponse thumbnail(HttpRequest r) {
        String videoId = Http.param(r, "videoId");
        byte[] data = r.getBody() == null ? new byte[0] : r.getBody();
        Call c = state.begin("youtube", "thumbnail_set", r);
        c.field("video_id", videoId).field("length", data.length);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = needAuth(r);
        if (auth != null) {
            return c.after(auth);
        }
        boolean notFound = false;
        String type = r.getContentType();
        if (type == null || !(type.startsWith("image/jpeg") || type.startsWith("image/png"))) {
            return c.after(Http.bad(400, "Content-Type must be image/jpeg or image/png"));
        }
        synchronized (state) {
            Video v = videoId == null ? null : state.youtube.videos.get(videoId);
            if (v == null || v.deleted) {
                v = null;
            } else {
                c.field("processing_status_at_call", processingOf(v, false));
                v.thumbnailSets++;
                Upload u = state.uploads.create("thumbnail-" + videoId, "youtube-thumbnail", videoId, data.length);
                u.append(data, 0, data.length);
                u.pieces = 1;
                u.complete = true;
            }
            if (v == null) {
                notFound = true;
            }
        }
        if (notFound) {
            return c.after(Http.bad(404, "Video not found"));
        }
        Map<String, Object> items = Http.map("default", Http.map("url", "https://i.ytimg.com/vi/" + videoId + "/default.jpg"));
        return c.after(Http.json(200, Http.map("kind", "youtube#thumbnailSetResponse", "items", Http.list(items))));
    }

    // ---- videos ---------------------------------------------------------------------------------------------------

    private String processingOf(Video v, boolean advance) {
        if (v.processingLeft > 0) {
            if (advance) {
                v.processingLeft--;
            }
            return "processing";
        }
        return v.processingFinal;
    }

    private Map<String, Object> view(Video v, String part, boolean advance) {
        List<String> parts = part == null ? List.of("snippet", "status") : Arrays.asList(part.split(","));
        String proc = processingOf(v, advance);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kind", "youtube#video");
        out.put("id", v.id);
        if (parts.contains("snippet")) {
            out.put("snippet", v.snippet);
        }
        if (parts.contains("status")) {
            Map<String, Object> st = new LinkedHashMap<>(v.status);
            switch (proc) {
                case "processing", "succeeded" -> st.put("uploadStatus", proc.equals("succeeded") ? "processed" : "uploaded");
                case "failed" -> {
                    st.put("uploadStatus", "failed");
                    st.put("failureReason", "conversion");
                }
                case "rejected" -> {
                    st.put("uploadStatus", "rejected");
                    st.put("rejectionReason", "copyright");
                }
                default -> st.put("uploadStatus", "uploaded");
            }
            out.put("status", st);
        }
        if (parts.contains("processingDetails")) {
            String ps = proc.equals("rejected") ? "succeeded" : proc;
            out.put("processingDetails", Http.map("processingStatus", ps));
        }
        if (parts.contains("recordingDetails") && v.recording != null) {
            out.put("recordingDetails", v.recording);
        }
        return out;
    }

    private HttpResponse get(HttpRequest r) {
        String ids = Http.param(r, "id");
        Call c = state.begin("youtube", "video_get", r);
        c.field("id", ids).field("part", Http.param(r, "part"));
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = needAuth(r);
        if (auth != null) {
            return c.after(auth);
        }
        List<Object> items = new ArrayList<>();
        synchronized (state) {
            for (String id : ids == null ? new String[0] : ids.split(",")) {
                Video v = state.youtube.videos.get(id);
                if (v != null && !v.deleted) {
                    v.checks++;
                    items.add(view(v, Http.param(r, "part"), true));
                }
            }
        }
        return c.after(Http.json(200, Http.map("kind", "youtube#videoListResponse", "items", items,
                "pageInfo", Http.map("totalResults", items.size(), "resultsPerPage", items.size()))));
    }

    private HttpResponse update(HttpRequest r) {
        Map<String, Object> body = Http.bodyMap(r);
        Call c = state.begin("youtube", "video_update", r);
        c.field("body", body).field("part", Http.param(r, "part"));
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = needAuth(r);
        if (auth != null) {
            return c.after(auth);
        }
        String part = Http.param(r, "part");
        List<String> parts = part == null ? List.of() : Arrays.asList(part.split(","));
        for (String key : body.keySet()) {
            if (!key.equals("id") && !parts.contains(key)) {
                return c.after(Http.bad(400, "The body has " + key + " but part does not name it"));
            }
        }
        HttpResponse answer;
        synchronized (state) {
            Video v = state.youtube.videos.get(Http.str(body.get("id")));
            if (v == null || v.deleted) {
                answer = Http.bad(404, "Video not found");
            } else if (body.containsKey("snippet")
                    && (Http.asMap(body.get("snippet")).get("title") == null || Http.asMap(body.get("snippet")).get("categoryId") == null)) {
                answer = Http.bad(400, "snippet needs title and categoryId");
            } else {
                if (body.containsKey("snippet")) {
                    v.snippet = Http.asMap(body.get("snippet"));
                }
                if (body.containsKey("status")) {
                    String uploadStatus = Http.str(v.status.get("uploadStatus"));
                    v.status = new LinkedHashMap<>(Http.asMap(body.get("status")));
                    v.status.put("uploadStatus", uploadStatus);
                }
                v.updates++;
                answer = Http.json(200, view(v, "snippet,status", false));
            }
        }
        return c.after(answer);
    }

    private HttpResponse delete(HttpRequest r) {
        String id = Http.param(r, "id");
        Call c = state.begin("youtube", "video_delete", r);
        c.field("id", id);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = needAuth(r);
        if (auth != null) {
            return c.after(auth);
        }
        HttpResponse answer;
        synchronized (state) {
            Video v = id == null ? null : state.youtube.videos.get(id);
            if (v == null || v.deleted) {
                answer = Http.bad(404, "Video not found");
            } else {
                v.deleted = true;
                answer = Http.empty(204);
            }
        }
        return c.after(answer);
    }

    private HttpResponse channels(HttpRequest r) {
        Call c = state.begin("youtube", "channels", r);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = needAuth(r);
        if (auth != null) {
            return c.after(auth);
        }
        Map<String, Object> item = Http.map("id", CHANNEL, "contentDetails",
                Http.map("relatedPlaylists", Http.map("uploads", UPLOADS)));
        return c.after(Http.json(200, Http.map("kind", "youtube#channelListResponse", "items", Http.list(item))));
    }

    private HttpResponse playlistItems(HttpRequest r) {
        Call c = state.begin("youtube", "playlist_items", r);
        c.field("playlistId", Http.param(r, "playlistId")).field("maxResults", Http.param(r, "maxResults"))
                .field("pageToken", Http.param(r, "pageToken"));
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse auth = needAuth(r);
        if (auth != null) {
            return c.after(auth);
        }
        if (!UPLOADS.equals(Http.param(r, "playlistId"))) {
            return c.after(Http.bad(404, "Playlist not found"));
        }
        int max = (int) Math.max(1, Math.min(50, Http.num(Http.param(r, "maxResults"), 5)));
        String token = Http.param(r, "pageToken");
        int offset = token != null && token.startsWith("P") ? (int) Http.num(token.substring(1), 0) : 0;
        List<Video> all;
        synchronized (state) {
            all = new ArrayList<>();
            for (Video v : state.youtube.videos.values()) {
                if (!v.deleted && v.publishedAt != null) {
                    all.add(v);
                }
            }
        }
        all.sort((a, b) -> b.publishedAt.compareTo(a.publishedAt) != 0 ? b.publishedAt.compareTo(a.publishedAt) : b.id.compareTo(a.id));
        List<Object> items = new ArrayList<>();
        for (int i = offset; i < Math.min(all.size(), offset + max); i++) {
            Video v = all.get(i);
            Map<String, Object> sn = new LinkedHashMap<>();
            sn.put("publishedAt", v.publishedAt);
            sn.put("title", v.snippet.get("title"));
            sn.put("description", v.snippet.get("description"));
            sn.put("resourceId", Http.map("kind", "youtube#video", "videoId", v.id));
            items.add(Http.map("kind", "youtube#playlistItem", "id", "pl-" + v.id, "snippet", sn,
                    "status", Http.map("privacyStatus", v.status.get("privacyStatus"))));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kind", "youtube#playlistItemListResponse");
        out.put("items", items);
        if (offset + items.size() < all.size()) {
            out.put("nextPageToken", "P" + (offset + items.size()));
        }
        if (offset > 0) {
            out.put("prevPageToken", "P" + Math.max(0, offset - max));
        }
        out.put("pageInfo", Http.map("totalResults", all.size(), "resultsPerPage", max));
        c.field("returned", items.size());
        return c.after(Http.json(200, out));
    }

    void seed(int count) {
        synchronized (state) {
            YouTube yt = state.youtube;
            long base = System.currentTimeMillis() - 3_600_000L * 24;
            for (int i = 0; i < count; i++) {
                yt.ids++;
                Video v = new Video();
                v.id = "vid" + String.format("%08d", yt.ids);
                v.snippet.put("title", "seed video " + (i + 1));
                v.snippet.put("description", "seeded");
                v.status.put("privacyStatus", "private");
                v.status.put("uploadStatus", "processed");
                v.publishedAt = Instant.ofEpochMilli(base + i * 1000L).toString();
                yt.videos.put(v.id, v);
            }
        }
    }

    Map<String, Object> objects() {
        List<Object> videos = new ArrayList<>();
        synchronized (state) {
            state.youtube.videos.values().forEach(v -> videos.add(Http.map("id", v.id, "title", v.snippet.get("title"),
                    "privacyStatus", v.status.get("privacyStatus"), "deleted", v.deleted, "checks", v.checks,
                    "thumbnail_sets", v.thumbnailSets, "updates", v.updates)));
        }
        return Http.map("videos", videos);
    }
}
