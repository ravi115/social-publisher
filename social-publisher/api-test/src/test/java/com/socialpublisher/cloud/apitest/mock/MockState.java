package com.socialpublisher.cloud.apitest.mock;

import io.karatelabs.http.HttpRequest;
import io.karatelabs.http.HttpResponse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Everything the mock remembers: the call log, the faults, and each platform's objects. */
final class MockState {
    static final Map<String, Set<String>> CALLS = Map.of(
            "instagram", Set.of("create_container", "container_status", "media_publish", "get_media", "list_media", "publishing_limit"),
            "youtube", Set.of("upload_start", "upload_piece", "upload_status", "thumbnail_set", "video_get", "video_update",
                    "video_delete", "channels", "playlist_items"),
            "linkedin", Set.of("init_image", "init_document", "init_video", "upload_image", "upload_document", "upload_part",
                    "upload_thumbnail", "upload_captions", "finalize_video", "video_status", "asset_status", "post_create",
                    "post_get", "post_update", "post_delete"),
            "files", Set.of("file_get", "file_head"));
    static final Set<String> KINDS = Set.of("fail", "timeout", "drop", "complete-then-hold", "slow", "close-after", "container", "processing",
            "fetch");
    static final long WAIT_MS = TimeUnit.MINUTES.toMillis(30);

    private final Object lock = new Object();
    private final AtomicInteger seq = new AtomicInteger();
    private final AtomicInteger faultSeq = new AtomicInteger();
    private final List<CallRecord> calls = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> counts = new HashMap<>();
    private final List<Fault> faults = new ArrayList<>();
    private final List<CallRecord> held = new ArrayList<>();
    private volatile CountDownLatch resetLatch = new CountDownLatch(1);

    Instagram instagram = new Instagram();
    YouTube youtube = new YouTube();
    LinkedIn linkedin = new LinkedIn();
    final Uploads uploads = new Uploads();

    /** Counts the call, finds its fault, and logs it. */
    Call begin(String platform, String call, HttpRequest request, Map<String, Object> attrs) {
        synchronized (lock) {
            int n = counts.merge(platform + "." + call, 1, Integer::sum);
            Fault hit = null;
            for (Fault f : faults) {
                if (!f.attaches() && f.platform.equals(platform) && f.call.equals(call) && f.covers(n)
                        && (!Boolean.TRUE.equals(f.params.get("complete")) || Boolean.TRUE.equals(attrs.get("complete")))) {
                    f.hits++;
                    hit = f;
                    break;
                }
            }
            CallRecord rec = new CallRecord(seq.incrementAndGet(), platform, call, n, request);
            if (hit != null) {
                rec.fault = hit.kind;
            }
            calls.add(rec);
            return new Call(this, rec, hit);
        }
    }

    Call begin(String platform, String call, HttpRequest request) {
        return begin(platform, call, request, Map.of());
    }

    /** The container or processing fault for the object that call number n creates, or null. */
    Fault attached(String platform, String call, int n, String kind) {
        synchronized (lock) {
            for (Fault f : faults) {
                if (f.kind.equals(kind) && f.platform.equals(platform) && f.call.equals(call) && f.covers(n)) {
                    f.hits++;
                    return f;
                }
            }
            return null;
        }
    }

    int count(String platform, String call) {
        synchronized (lock) {
            return counts.getOrDefault(platform + "." + call, 0);
        }
    }

    Fault addFault(String platform, String call, int nth, int times, String kind, Map<String, Object> params) {
        synchronized (lock) {
            Fault f = new Fault(faultSeq.incrementAndGet(), platform, call, nth, times, kind, params);
            faults.add(f);
            return f;
        }
    }

    List<Fault> faults() {
        synchronized (lock) {
            return new ArrayList<>(faults);
        }
    }

    void clearFaults() {
        synchronized (lock) {
            faults.clear();
        }
    }

    List<CallRecord> calls() {
        return calls;
    }

    Map<String, Integer> counts() {
        synchronized (lock) {
            return new TreeMap<>(counts);
        }
    }

    /** Blocks the caller until /mock/release (or reset). */
    void hold(CallRecord rec) {
        CountDownLatch latch = new CountDownLatch(1);
        rec.latch = latch;
        rec.held = true;
        synchronized (lock) {
            held.add(rec);
        }
        try {
            latch.await(WAIT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            rec.held = false;
            synchronized (lock) {
                held.remove(rec);
            }
        }
    }

    int release(String platform, String call) {
        List<CallRecord> toRelease = new ArrayList<>();
        synchronized (lock) {
            for (CallRecord r : held) {
                if ((platform == null || r.platform.equals(platform)) && (call == null || r.call.equals(call))) {
                    toRelease.add(r);
                }
            }
        }
        toRelease.forEach(r -> r.latch.countDown());
        return toRelease.size();
    }

    int heldCount() {
        synchronized (lock) {
            return held.size();
        }
    }

    /** Blocks until reset: the answer of a timeout fault never comes. */
    void awaitReset() {
        try {
            resetLatch.await(WAIT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void reset() {
        CountDownLatch old = resetLatch;
        List<CallRecord> toRelease;
        synchronized (lock) {
            resetLatch = new CountDownLatch(1);
            calls.clear();
            counts.clear();
            faults.clear();
            toRelease = new ArrayList<>(held);
            instagram = new Instagram();
            youtube = new YouTube();
            linkedin = new LinkedIn();
            uploads.clear();
        }
        toRelease.forEach(r -> r.latch.countDown());
        old.countDown();
    }

    /** One logged call. */
    static final class CallRecord {
        final int seq;
        final long at = System.currentTimeMillis();
        final String platform;
        final String call;
        final int n;
        final String method;
        final String path;
        final String query;
        final String token;
        final Map<String, Object> headers = new LinkedHashMap<>();
        final Map<String, Object> fields = new LinkedHashMap<>();
        volatile int status;
        /** When the answer left (a slow answer: when its delay ends); 0 while the call is still open. */
        volatile long end;
        volatile String fault;
        volatile boolean held;
        volatile CountDownLatch latch;

        CallRecord(int seq, String platform, String call, int n, HttpRequest r) {
            this.seq = seq;
            this.platform = platform;
            this.call = call;
            this.n = n;
            this.method = r.getMethod();
            this.path = Http.path(r);
            this.query = Http.query(r);
            this.token = Http.bearer(r);
            for (String h : new String[]{"Content-Range", "Content-Length", "Content-Type", "X-Upload-Content-Length",
                    "X-Upload-Content-Type", "Range", "Linkedin-Version", "X-Restli-Protocol-Version", "X-RestLi-Method",
                    "media-type-family", "offset", "file_size"}) {
                String v = r.getHeader(h);
                if (v != null) {
                    headers.put(h, v);
                }
            }
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("seq", seq);
            m.put("at", at);
            m.put("end", end);
            m.put("platform", platform);
            m.put("call", call);
            m.put("n", n);
            m.put("method", method);
            m.put("path", path);
            m.put("query", query);
            m.put("status", status);
            m.put("fault", fault);
            m.put("held", held);
            m.put("token", token);
            m.put("headers", headers);
            m.put("fields", fields);
            return m;
        }
    }

    /** One call being served: apply its fault before and after the work. */
    static final class Call {
        final MockState state;
        final CallRecord rec;
        final Fault fault;
        private boolean dropAfterWork;

        Call(MockState state, CallRecord rec, Fault fault) {
            this.state = state;
            this.rec = rec;
            this.fault = fault;
        }

        Call field(String key, Object value) {
            rec.fields.put(key, value);
            return this;
        }

        /** The answer of a fault that stops the call before any work, or null to go on. */
        HttpResponse before() {
            return before(false);
        }

        /** With dropLater a drop fault lets the work happen first (a half-sent file). */
        HttpResponse before(boolean dropLater) {
            if (fault == null) {
                return null;
            }
            switch (fault.kind) {
                case "fail" -> {
                    if (fault.params.get("html") != null) {
                        // A proxy or gateway page instead of the platform's JSON.
                        HttpResponse page = new HttpResponse();
                        page.setStatus(fault.status());
                        page.setHeader("Content-Type", "text/html");
                        page.setBody(String.valueOf(fault.params.get("html")), io.karatelabs.common.ResourceType.HTML);
                        rec.status = fault.status();
                        rec.end = System.currentTimeMillis();
                        return page;
                    }
                    HttpResponse r = Http.bad(fault.status(), String.valueOf(fault.params.getOrDefault("message", "injected failure")));
                    rec.status = r.getStatus();
                    rec.end = System.currentTimeMillis();
                    return r;
                }
                case "timeout" -> {
                    state.awaitReset();
                    rec.status = 0;
                    rec.end = System.currentTimeMillis();
                    return Http.reset();
                }
                case "drop" -> {
                    if (dropLater) {
                        dropAfterWork = true;
                        return null;
                    }
                    rec.status = 0;
                    rec.end = System.currentTimeMillis();
                    return Http.reset();
                }
                default -> {
                    return null;
                }
            }
        }

        boolean dropsAfterWork() {
            return dropAfterWork;
        }

        /** Hold or delay the answer as the fault says; the work is already done. */
        HttpResponse after(HttpResponse response) {
            if (dropAfterWork) {
                rec.status = 0;
                rec.end = System.currentTimeMillis();
                return Http.reset();
            }
            rec.status = response.getStatus();
            long delay = 0;
            if (fault != null) {
                switch (fault.kind) {
                    case "complete-then-hold" -> state.hold(rec);
                    case "slow" -> {
                        delay = Http.num(fault.params.get("ms"), 1000);
                        response.setDelay((int) delay);
                    }
                    // Answers, then the server closes the connection: the client's pooled one is gone for the next call.
                    case "close-after" -> response.setHeader("Connection", "close");
                    default -> {
                    }
                }
            }
            rec.end = System.currentTimeMillis() + delay;
            return response;
        }
    }

    static final class Instagram {
        final Map<String, Container> containers = new LinkedHashMap<>();
        final List<Media> media = new ArrayList<>();
        int ids;
    }

    static final class Container {
        String id;
        String userId;
        Map<String, Object> fields;
        int inProgressLeft;
        String finalStatus = "FINISHED";
        String message;
        String mediaId;
        int publishCalls;
        int statusChecks;
        /** True while the mock, as Instagram does, downloads the container's video_url. */
        volatile boolean fetching;
        long notBefore;
    }

    static final class Media {
        String id;
        String userId;
        String containerId;
        String caption;
        String mediaType;
        String productType;
        String permalink;
        String timestamp;
        String thumbnailUrl;
        String mediaUrl;
        long createdAt;
    }

    static final class YouTube {
        final Map<String, Session> sessions = new LinkedHashMap<>();
        final Map<String, Video> videos = new LinkedHashMap<>();
        int ids;
    }

    static final class Session {
        String id;
        long size;
        String type;
        Map<String, Object> metadata;
        String part;
        int processingCount;
        String processingFinal = "succeeded";
        String videoId;
        boolean complete;
    }

    static final class Video {
        String id;
        Map<String, Object> snippet = new LinkedHashMap<>();
        Map<String, Object> status = new LinkedHashMap<>();
        Map<String, Object> recording;
        int processingLeft;
        String processingFinal = "succeeded";
        int checks;
        int thumbnailSets;
        String publishedAt;
        boolean deleted;
        int updates;
    }

    static final class LinkedIn {
        final Map<String, Asset> assets = new LinkedHashMap<>();
        final Map<String, Post> posts = new LinkedHashMap<>();
        int ids;
    }

    static final class Asset {
        String urn;
        String kind;
        String owner;
        long size;
        final List<Part> parts = new ArrayList<>();
        String uploadId;
        String thumbnailId;
        String captionsId;
        boolean finalized;
        int finalizeCalls;
        int processingLeft;
        String processingFinal = "AVAILABLE";
        int checks;
    }

    static final class Part {
        int index;
        long first;
        long last;
        String uploadId;
    }

    static final class Post {
        String urn;
        Map<String, Object> body;
        boolean deleted;
        int updates;
    }

    static Set<String> names(String platform) {
        return new TreeSet<>(CALLS.getOrDefault(platform, Set.of()));
    }
}
