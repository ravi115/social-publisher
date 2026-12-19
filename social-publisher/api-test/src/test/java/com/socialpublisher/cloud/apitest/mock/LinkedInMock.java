package com.socialpublisher.cloud.apitest.mock;

import com.socialpublisher.cloud.apitest.mock.MockState.Asset;
import com.socialpublisher.cloud.apitest.mock.MockState.Call;
import com.socialpublisher.cloud.apitest.mock.MockState.LinkedIn;
import com.socialpublisher.cloud.apitest.mock.MockState.Part;
import com.socialpublisher.cloud.apitest.mock.MockState.Post;
import com.socialpublisher.cloud.apitest.mock.Uploads.Upload;
import io.karatelabs.http.HttpRequest;
import io.karatelabs.http.HttpResponse;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** LinkedIn REST API: upload addresses, parts, posts. See knowledgebase/curl/linkedin.md. */
final class LinkedInMock {
    static final long PART_BYTES = 4L * 1024 * 1024;
    private static final Set<String> UPDATABLE = Set.of("commentary", "contentCallToActionLabel", "contentLandingPage");

    private final MockState state;
    private final AtomicInteger uploadIds = new AtomicInteger();

    LinkedInMock(MockState state) {
        this.state = state;
    }

    boolean handles(String path) {
        return path.startsWith("/rest/") || path.startsWith("/li-upload/");
    }

    HttpResponse handle(HttpRequest r, String path) {
        String m = r.getMethod();
        if (path.startsWith("/li-upload/")) {
            return upload(r, path.substring("/li-upload/".length()));
        }
        String[] seg = path.substring("/rest/".length()).split("/", 2);
        String kind = seg[0];
        String rest = seg.length > 1 ? Http.decode(seg[1]) : null;
        switch (kind) {
            case "images", "documents", "videos" -> {
                String action = Http.param(r, "action");
                if (m.equals("POST") && "initializeUpload".equals(action)) {
                    return init(r, kind);
                }
                if (m.equals("POST") && "finalizeUpload".equals(action) && kind.equals("videos")) {
                    return finalizeVideo(r);
                }
                if (m.equals("GET") && rest != null) {
                    return assetStatus(r, kind, rest);
                }
            }
            case "posts" -> {
                if (m.equals("POST") && rest == null) {
                    return createPost(r);
                }
                if (rest != null) {
                    switch (m) {
                        case "GET" -> {
                            return getPost(r, rest);
                        }
                        case "POST" -> {
                            return updatePost(r, rest);
                        }
                        case "DELETE" -> {
                            return deletePost(r, rest);
                        }
                        default -> {
                        }
                    }
                }
            }
            default -> {
            }
        }
        return Http.json(404, Http.map("status", 404, "message", "Unknown path " + path));
    }

    private static HttpResponse error(int status, String message) {
        return Http.json(status, Http.map("status", status, "message", message));
    }

    /** The headers every /rest call needs. */
    private HttpResponse check(HttpRequest r) {
        if (Http.bearer(r) == null) {
            return error(401, "Empty or invalid access token");
        }
        if (r.getHeader("Linkedin-Version") == null) {
            return error(400, "Missing Linkedin-Version header");
        }
        if (!"2.0.0".equals(r.getHeader("X-Restli-Protocol-Version"))) {
            return error(400, "X-Restli-Protocol-Version 2.0.0 is required");
        }
        return null;
    }

    // ---- uploads --------------------------------------------------------------------------------------------------

    private HttpResponse init(HttpRequest r, String kind) {
        String name = "init_" + kind.substring(0, kind.length() - 1);
        Map<String, Object> body = Http.bodyMap(r);
        Map<String, Object> req = Http.asMap(body.get("initializeUploadRequest"));
        Call c = state.begin("linkedin", name, r);
        c.field("body", body);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse bad = check(r);
        if (bad != null) {
            return c.after(bad);
        }
        String owner = Http.str(req.get("owner"));
        if (owner == null || !owner.startsWith("urn:li:person:")) {
            return c.after(error(400, "initializeUploadRequest.owner must be urn:li:person:<id>"));
        }
        boolean video = kind.equals("videos");
        long size = Http.num(req.get("fileSizeBytes"), -1);
        if (video && size <= 0) {
            return c.after(error(400, "fileSizeBytes is required"));
        }
        Fault processing = video ? state.attached("linkedin", "init_video", c.rec.n, "processing") : null;
        String base = Http.base(r);
        Map<String, Object> value = new LinkedHashMap<>();
        synchronized (state) {
            LinkedIn li = state.linkedin;
            li.ids++;
            Asset a = new Asset();
            a.kind = kind.substring(0, kind.length() - 1);
            a.urn = "urn:li:" + a.kind + ":C" + String.format("%010d", li.ids);
            a.owner = owner;
            a.size = size;
            li.assets.put(a.urn, a);
            long expires = System.currentTimeMillis() + 30L * 86_400_000L;
            if (!video) {
                a.uploadId = newUpload(a.kind, a.urn, -1);
                value.put("uploadUrlExpiresAt", expires);
                value.put("uploadUrl", base + "/li-upload/" + a.uploadId);
                value.put(a.kind, a.urn);
            } else {
                if (processing != null) {
                    a.processingLeft = (int) Http.num(processing.params.get("count"), 0);
                    a.processingFinal = Http.str(processing.params.getOrDefault("final", "AVAILABLE"));
                }
                List<Object> instructions = new ArrayList<>();
                for (long first = 0, i = 0; first < size; first += PART_BYTES, i++) {
                    Part p = new Part();
                    p.index = (int) i;
                    p.first = first;
                    p.last = Math.min(size, first + PART_BYTES) - 1;
                    p.uploadId = newUpload("part", a.urn, p.last - p.first + 1);
                    a.parts.add(p);
                    instructions.add(Http.map("firstByte", p.first, "lastByte", p.last, "uploadUrl", base + "/li-upload/" + p.uploadId));
                }
                value.put("video", a.urn);
                value.put("uploadToken", "");
                value.put("uploadUrlsExpireAt", expires);
                value.put("uploadInstructions", instructions);
                if (Boolean.TRUE.equals(req.get("uploadThumbnail"))) {
                    a.thumbnailId = newUpload("thumbnail", a.urn, -1);
                    value.put("thumbnailUploadUrl", base + "/li-upload/" + a.thumbnailId);
                }
                if (Boolean.TRUE.equals(req.get("uploadCaptions"))) {
                    a.captionsId = newUpload("captions", a.urn, -1);
                    value.put("captionsUploadUrl", base + "/li-upload/" + a.captionsId);
                }
                state.uploads.create(a.urn, "linkedin-video", a.urn, size);
                c.field("parts", a.parts.size()).field("file_size", size);
            }
            c.field("urn", a.urn);
        }
        return c.after(Http.json(200, Http.map("value", value)));
    }

    private String newUpload(String kind, String urn, long expected) {
        String id = "li-" + kind + "-" + urn.substring(urn.lastIndexOf(':') + 1) + "-" + uploadIds.incrementAndGet();
        state.uploads.create(id, "linkedin-" + kind, urn, expected);
        return id;
    }

    private HttpResponse upload(HttpRequest r, String id) {
        Upload u = state.uploads.get(id);
        String kind = u == null ? "unknown" : u.kind.substring("linkedin-".length());
        String name = switch (kind) {
            case "image" -> "upload_image";
            case "document" -> "upload_document";
            case "part" -> "upload_part";
            case "thumbnail" -> "upload_thumbnail";
            case "captions" -> "upload_captions";
            default -> "upload_part";
        };
        byte[] data = r.getBody() == null ? new byte[0] : r.getBody();
        Call c = state.begin("linkedin", name, r);
        c.field("upload", id).field("length", data.length).field("owner", u == null ? null : u.owner);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        if (u == null) {
            return c.after(error(404, "Upload address not found"));
        }
        if (!r.getMethod().equals(kind.equals("captions") ? "POST" : "PUT")) {
            return c.after(error(405, "Method " + r.getMethod() + " is not allowed for " + kind));
        }
        HttpResponse answer;
        synchronized (u) {
            answer = switch (kind) {
                case "part" -> storePart(u, data, c);
                case "thumbnail" -> {
                    if (!"STILLIMAGE".equals(r.getHeader("media-type-family"))) {
                        yield error(400, "Header media-type-family: STILLIMAGE is required for the cover");
                    }
                    yield store(u, data, 201);
                }
                default -> store(u, data, 201);
            };
        }
        c.field("received", u.bytes);
        return c.after(answer);
    }

    private HttpResponse store(Upload u, byte[] data, int status) {
        if (u.pieces > 0 && u.bytes != data.length) {
            u.conflict = true;
        }
        if (u.pieces == 0) {
            u.append(data, 0, data.length);
        } else {
            u.resends++;
        }
        u.pieces++;
        u.complete = true;
        return Http.empty(status);
    }

    private HttpResponse storePart(Upload u, byte[] data, Call c) {
        Asset a;
        Part part = null;
        synchronized (state) {
            a = state.linkedin.assets.get(u.owner);
            if (a != null) {
                for (Part p : a.parts) {
                    if (p.uploadId.equals(u.id)) {
                        part = p;
                    }
                }
            }
        }
        if (part == null) {
            return error(404, "Part not found");
        }
        if (data.length != part.last - part.first + 1) {
            return error(400, "The part has " + data.length + " bytes, firstByte to lastByte is " + (part.last - part.first + 1));
        }
        MessageDigest d = Uploads.sha256();
        d.update(data);
        String hash = Http.hex(d.digest());
        String etag = "\"" + hash.substring(0, 32) + "\"";
        Upload whole = state.uploads.get(a.urn);
        synchronized (whole) {
            if (u.pieces == 0) {
                u.append(data, 0, data.length);
                u.etag = etag;
                u.complete = true;
                if (whole.pieces == part.index) {
                    whole.append(data, 0, data.length);
                    whole.pieces++;
                    whole.complete = whole.pieces == a.parts.size();
                } else {
                    whole.outOfOrder = true;
                }
            } else {
                u.resends++;
                if (!etag.equals(u.etag)) {
                    u.conflict = true;
                    whole.conflict = true;
                }
            }
            u.pieces++;
            c.field("part_index", part.index).field("etag", u.etag).field("part_bytes_in_order", !whole.outOfOrder);
        }
        return Http.empty(200, "ETag", u.etag);
    }

    private HttpResponse finalizeVideo(HttpRequest r) {
        Map<String, Object> body = Http.bodyMap(r);
        Map<String, Object> req = Http.asMap(body.get("finalizeUploadRequest"));
        Call c = state.begin("linkedin", "finalize_video", r);
        c.field("body", body);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse bad = check(r);
        if (bad != null) {
            return c.after(bad);
        }
        HttpResponse answer;
        synchronized (state) {
            Asset a = state.linkedin.assets.get(Http.str(req.get("video")));
            if (a == null || !a.kind.equals("video")) {
                answer = error(404, "Video not found");
            } else {
                a.finalizeCalls++;
                List<Object> ids = Http.asList(req.get("uploadedPartIds"));
                List<String> expected = new ArrayList<>();
                boolean allIn = true;
                for (Part p : a.parts) {
                    Upload u = state.uploads.get(p.uploadId);
                    allIn &= u != null && u.complete;
                    expected.add(u == null ? null : u.etag);
                }
                boolean etagsOk = ids.size() == expected.size();
                for (int i = 0; etagsOk && i < ids.size(); i++) {
                    etagsOk = expected.get(i) != null && expected.get(i).equals(Http.str(ids.get(i)));
                }
                c.field("video", a.urn).field("all_parts_received", allIn).field("etags_ok", etagsOk).field("etags", ids);
                if (!allIn) {
                    answer = error(400, "Not every part has been uploaded");
                } else if (!etagsOk) {
                    answer = error(400, "uploadedPartIds do not match the parts' ETags in order");
                } else {
                    a.finalized = true;
                    answer = Http.empty(200);
                }
            }
        }
        return c.after(answer);
    }

    private String statusOf(Asset a, boolean advance) {
        if (!a.kind.equals("video")) {
            Upload u = state.uploads.get(a.uploadId);
            return u != null && u.complete ? "AVAILABLE" : "WAITING_UPLOAD";
        }
        if (!a.finalized) {
            return "WAITING_UPLOAD";
        }
        if (a.processingLeft > 0) {
            if (advance) {
                a.processingLeft--;
            }
            return "PROCESSING";
        }
        return a.processingFinal;
    }

    private HttpResponse assetStatus(HttpRequest r, String kind, String urn) {
        String name = kind.equals("videos") ? "video_status" : "asset_status";
        Call c = state.begin("linkedin", name, r);
        c.field("urn", urn);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse bad = check(r);
        if (bad != null) {
            return c.after(bad);
        }
        HttpResponse answer;
        synchronized (state) {
            Asset a = state.linkedin.assets.get(urn);
            if (a == null) {
                answer = error(404, "Not found: " + urn);
            } else {
                a.checks++;
                String status = statusOf(a, true);
                Map<String, Object> out = Http.map("id", a.urn, "status", status);
                if (status.equals("PROCESSING_FAILED")) {
                    out.put("processingFailureReason", "mock processing failure");
                }
                c.field("status", status);
                answer = Http.json(200, out);
            }
        }
        return c.after(answer);
    }

    // ---- posts ----------------------------------------------------------------------------------------------------

    private HttpResponse createPost(HttpRequest r) {
        Map<String, Object> body = Http.bodyMap(r);
        Call c = state.begin("linkedin", "post_create", r);
        c.field("body", body);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse bad = check(r);
        if (bad != null) {
            return c.after(bad);
        }
        String problem = null;
        String author = Http.str(body.get("author"));
        if (author == null || !author.startsWith("urn:li:person:")) {
            problem = "author must be urn:li:person:<id>";
        } else if (!"PUBLISHED".equals(body.get("lifecycleState"))) {
            problem = "lifecycleState must be PUBLISHED";
        }
        for (String key : body.keySet()) {
            if (key.endsWith("_url") && problem == null) {
                problem = "The caller's link field " + key + " must be removed before posting";
            }
        }
        HttpResponse answer = null;
        synchronized (state) {
            if (problem == null) {
                List<String> urns = new ArrayList<>();
                collectUrns(body.get("content"), urns);
                for (String urn : urns) {
                    Asset a = state.linkedin.assets.get(urn);
                    if (a == null) {
                        problem = "Unknown media " + urn;
                    } else if (!statusOf(a, false).equals("AVAILABLE")) {
                        problem = "Media " + urn + " is not AVAILABLE (" + statusOf(a, false) + ")";
                    }
                }
            }
            if (problem != null) {
                answer = error(422, problem);
            } else {
                LinkedIn li = state.linkedin;
                li.ids++;
                Post p = new Post();
                p.urn = "urn:li:share:" + (7_000_000_000_000_000_000L + li.ids);
                p.body = body;
                li.posts.put(p.urn, p);
                c.field("post_urn", p.urn);
                answer = Http.empty(201, "x-restli-id", p.urn);
            }
        }
        return c.after(answer);
    }

    private void collectUrns(Object o, List<String> out) {
        if (o instanceof Map<?, ?> m) {
            m.forEach((k, v) -> {
                if (v instanceof String s && s.startsWith("urn:li:") && (k.equals("id") || k.equals("thumbnail"))) {
                    out.add(s);
                } else {
                    collectUrns(v, out);
                }
            });
        } else if (o instanceof List<?> l) {
            l.forEach(i -> collectUrns(i, out));
        }
    }

    private HttpResponse getPost(HttpRequest r, String urn) {
        Call c = state.begin("linkedin", "post_get", r);
        c.field("urn", urn);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse bad = check(r);
        if (bad != null) {
            return c.after(bad);
        }
        HttpResponse answer;
        synchronized (state) {
            Post p = state.linkedin.posts.get(urn);
            if (p == null || p.deleted) {
                answer = error(404, "Post not found");
            } else {
                Map<String, Object> out = new LinkedHashMap<>(p.body);
                out.put("id", p.urn);
                out.put("lifecycleState", "PUBLISHED");
                answer = Http.json(200, out);
            }
        }
        return c.after(answer);
    }

    private HttpResponse updatePost(HttpRequest r, String urn) {
        Map<String, Object> body = Http.bodyMap(r);
        Call c = state.begin("linkedin", "post_update", r);
        c.field("urn", urn).field("body", body);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse bad = check(r);
        if (bad != null) {
            return c.after(bad);
        }
        if (!"PARTIAL_UPDATE".equals(r.getHeader("X-RestLi-Method"))) {
            return c.after(error(400, "X-RestLi-Method: PARTIAL_UPDATE is required"));
        }
        Map<String, Object> set = Http.asMap(Http.asMap(body.get("patch")).get("$set"));
        HttpResponse answer;
        synchronized (state) {
            Post p = state.linkedin.posts.get(urn);
            if (p == null || p.deleted) {
                answer = error(404, "Post not found");
            } else if (set.isEmpty() || !UPDATABLE.containsAll(set.keySet())) {
                answer = error(400, "Only " + UPDATABLE + " can change, in patch.$set");
            } else {
                p.body.putAll(set);
                p.updates++;
                answer = Http.empty(204);
            }
        }
        return c.after(answer);
    }

    private HttpResponse deletePost(HttpRequest r, String urn) {
        Call c = state.begin("linkedin", "post_delete", r);
        c.field("urn", urn);
        HttpResponse early = c.before();
        if (early != null) {
            return early;
        }
        HttpResponse bad = check(r);
        if (bad != null) {
            return c.after(bad);
        }
        if (!"DELETE".equals(r.getHeader("X-RestLi-Method"))) {
            return c.after(error(400, "X-RestLi-Method: DELETE is required"));
        }
        synchronized (state) {
            Post p = state.linkedin.posts.get(urn);
            if (p != null) {
                p.deleted = true;
            }
        }
        return c.after(Http.empty(204));
    }

    Map<String, Object> objects() {
        List<Object> posts = new ArrayList<>();
        List<Object> assets = new ArrayList<>();
        synchronized (state) {
            state.linkedin.posts.values().forEach(p -> posts.add(Http.map("urn", p.urn, "deleted", p.deleted, "updates", p.updates, "body", p.body)));
            state.linkedin.assets.values().forEach(a -> assets.add(Http.map("urn", a.urn, "kind", a.kind, "owner", a.owner,
                    "parts", a.parts.size(), "finalized", a.finalized, "finalize_calls", a.finalizeCalls, "checks", a.checks)));
        }
        return Http.map("posts", posts, "assets", assets);
    }
}
