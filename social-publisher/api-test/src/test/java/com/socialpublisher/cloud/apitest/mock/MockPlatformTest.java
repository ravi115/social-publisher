package com.socialpublisher.cloud.apitest.mock;

import net.minidev.json.JSONValue;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the mock on its own, as a client sees it: every platform's happy path, every fault kind, the file modes.
 * Run with {@code gradle :api-test:mockTest}.
 */
@Tag("mock")
class MockPlatformTest {
    static MockPlatform mock;
    static HttpClient http;
    static String base;
    static final String H = "http://mock.test"; // the Host the "app" would use; only its shape matters

    @BeforeAll
    static void start() {
        mock = MockPlatform.start(0);
        base = mock.url();
        http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterAll
    static void stop() {
        mock.stop();
    }

    @BeforeEach
    void reset() throws Exception {
        assertEquals(200, send("POST", "/mock/reset", null).status);
    }

    // ---- client helpers -------------------------------------------------------------------------------------------

    record R(int status, byte[] body, java.net.http.HttpHeaders headers) {
        String text() {
            return new String(body, StandardCharsets.UTF_8);
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> json() {
            return (Map<String, Object>) JSONValue.parse(text());
        }

        String header(String n) {
            return headers.firstValue(n).orElse(null);
        }
    }

    static R send(String method, String path, Object json, String... headers) throws Exception {
        return sendRaw(method, path.startsWith("http") ? path : base + path,
                json == null ? new byte[0] : (json instanceof byte[] b ? b : JSONValue.toJSONString(json).getBytes(StandardCharsets.UTF_8)),
                json instanceof byte[] ? null : "application/json", Duration.ofSeconds(30), headers);
    }

    static R sendRaw(String method, String url, byte[] body, String type, Duration timeout, String... headers) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(timeout);
        if (type != null && body.length > 0) {
            b.header("Content-Type", type);
        }
        for (int i = 0; i < headers.length; i += 2) {
            if (!headers[i].equalsIgnoreCase("Content-Length")) { // set by the client
                b.header(headers[i], headers[i + 1]);
            }
        }
        b.method(method, body.length == 0 && (method.equals("GET") || method.equals("DELETE") || method.equals("HEAD"))
                ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
        HttpResponse<byte[]> r = http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
        return new R(r.statusCode(), r.body(), r.headers());
    }

    static Map<String, Object> map(Object... kv) {
        return Http.map(kv);
    }

    static void fault(Object... kv) throws Exception {
        R r = send("POST", "/mock/faults", map(kv));
        assertEquals(200, r.status, r.text());
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> calls(String platform, String call) throws Exception {
        return (List<Map<String, Object>>) (List<?>) Http.asList(send("GET", "/mock/calls?platform=" + platform + "&call=" + call, null).json().get("calls"));
    }

    static int callCount(String platform, String call) throws Exception {
        return calls(platform, call).size();
    }

    static String enc(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    static String sha(byte[] data) throws Exception {
        return Http.hex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    static final String BEARER = "Authorization", TOKEN = "Bearer tok-test";

    // ---- sign-in stays as it was ----------------------------------------------------------------------------------

    @Test
    void signInScenariosStillWork() throws Exception {
        R bad = sendRaw("POST", base + "/token", "code=bad".getBytes(), "application/x-www-form-urlencoded", Duration.ofSeconds(5));
        assertEquals(400, bad.status);
        assertEquals("invalid_grant", bad.json().get("error"));
        R ok = sendRaw("POST", base + "/token", "code=good".getBytes(), "application/x-www-form-urlencoded", Duration.ofSeconds(5));
        assertEquals("tok-good", ok.json().get("access_token"));
        R noperm = sendRaw("POST", base + "/token", "code=noperm".getBytes(), "application/x-www-form-urlencoded", Duration.ofSeconds(5));
        assertEquals("openid", noperm.json().get("scope"));
        R li = sendRaw("POST", base + "/oauth/v2/accessToken", "code=short".getBytes(), "application/x-www-form-urlencoded", Duration.ofSeconds(5));
        assertEquals(1, ((Number) li.json().get("expires_in")).intValue());
        R ig = sendRaw("POST", base + "/v27.0/oauth/access_token", "code=two".getBytes(), "application/x-www-form-urlencoded", Duration.ofSeconds(5));
        assertEquals("tok-two", ig.json().get("access_token"));
        assertEquals(2, Http.asList(send("GET", "/v27.0/me/assigned_instagram_accounts", null, BEARER, "Bearer tok-two").json().get("data")).size());
        assertEquals(0, Http.asList(send("GET", "/v27.0/me/assigned_instagram_accounts", null, BEARER, "Bearer tok-none").json().get("data")).size());
        assertEquals(1, Http.asList(send("GET", "/v27.0/debug_token?input_token=tok-noperm", null).json().get("data") == null ? List.of() :
                Http.asList(Http.asMap(send("GET", "/v27.0/debug_token?input_token=tok-noperm", null).json().get("data")).get("scopes"))).size());
        assertEquals("li-x", send("GET", "/v2/userinfo", null, BEARER, "Bearer tok-x").json().get("sub"));
        assertEquals("UC1", Http.asMap(Http.asList(send("GET", "/youtube/v3/channels?part=snippet&mine=true", null).json().get("items")).get(0)).get("id"));
        assertEquals(404, send("GET", "/nothing/here", null).status);
    }

    // ---- Instagram ------------------------------------------------------------------------------------------------

    @Test
    void instagramHappyPathWithContainerProgressAndOnePublish() throws Exception {
        fault("platform", "instagram", "kind", "container", "inProgress", 2, "final", "FINISHED");
        R created = send("POST", "/v27.0/1001/media", map("media_type", "REELS", "video_url", "https://x.test/v.mp4", "caption", "hi"), BEARER, TOKEN);
        assertEquals(200, created.status, created.text());
        String cid = (String) created.json().get("id");
        assertEquals("IN_PROGRESS", send("GET", "/v27.0/" + cid + "?fields=status_code,status", null, BEARER, TOKEN).json().get("status_code"));
        // publishing before the container is ready is refused, as Instagram does
        R early = send("POST", "/v27.0/1001/media_publish", map("creation_id", cid), BEARER, TOKEN);
        assertEquals(400, early.status);
        assertEquals("IN_PROGRESS", send("GET", "/v27.0/" + cid + "?fields=status_code", null, BEARER, TOKEN).json().get("status_code"));
        assertEquals("FINISHED", send("GET", "/v27.0/" + cid + "?fields=status_code", null, BEARER, TOKEN).json().get("status_code"));
        R pub = send("POST", "/v27.0/1001/media_publish", map("creation_id", cid), BEARER, TOKEN);
        assertEquals(200, pub.status, pub.text());
        String mediaId = (String) pub.json().get("id");
        assertEquals("PUBLISHED", send("GET", "/v27.0/" + cid + "?fields=status_code", null, BEARER, TOKEN).json().get("status_code"));
        // a second publish is a duplicate: refused, and visible in the call log
        assertEquals(400, send("POST", "/v27.0/1001/media_publish", map("creation_id", cid), BEARER, TOKEN).status);
        List<Map<String, Object>> publishes = calls("instagram", "media_publish");
        assertEquals(3, publishes.size());
        assertEquals(3, ((Number) Http.asMap(publishes.get(2).get("fields")).get("publish_calls_for_container")).intValue()); // every attempt counts
        Map<String, Object> media = send("GET", "/v27.0/" + mediaId + "?fields=id,permalink,media_type,media_product_type,timestamp", null, BEARER, TOKEN).json();
        assertEquals("VIDEO", media.get("media_type"));
        assertEquals("REELS", media.get("media_product_type"));
        assertTrue(media.get("permalink").toString().startsWith("https://www.instagram.com/reel/"));
        // what the caller sent was recorded unchanged
        Map<String, Object> fields = Http.asMap(Http.asMap(calls("instagram", "create_container").get(0).get("fields")).get("body"));
        assertEquals("hi", fields.get("caption"));
        assertEquals("tok-test", calls("instagram", "create_container").get(0).get("token"));
        Map<String, Object> quota = Http.asMap(Http.asList(send("GET", "/v27.0/1001/content_publishing_limit?fields=quota_usage,config", null, BEARER, TOKEN).json().get("data")).get(0));
        assertEquals(1, ((Number) quota.get("quota_usage")).intValue());
    }

    @Test
    void instagramFetchReadsTheLinkLikeInstagramAndEndsInErrorWhenTooLargeOrCut() throws Exception {
        long size = 3_000_000;
        String link = base + "/files/range/reel.mp4?size=" + size;
        fault("platform", "instagram", "kind", "fetch", "nth", 1);
        fault("platform", "instagram", "kind", "fetch", "nth", 2, "maxBytes", size - 1);
        fault("platform", "instagram", "kind", "fetch", "nth", 3, "cutAt", 1_000_000);
        String ok = (String) send("POST", "/v27.0/1001/media", map("media_type", "REELS", "video_url", link), BEARER, TOKEN).json().get("id");
        String big = (String) send("POST", "/v27.0/1001/media", map("media_type", "REELS", "video_url", link), BEARER, TOKEN).json().get("id");
        String cut = (String) send("POST", "/v27.0/1001/media", map("media_type", "REELS", "video_url", link), BEARER, TOKEN).json().get("id");
        Map<String, Object> okStatus = waitContainer(ok);
        assertEquals("FINISHED", okStatus.get("status_code"));
        Map<String, Object> got = send("GET", "/mock/received?upload=" + ok, null).json();
        assertEquals(size, ((Number) got.get("bytes")).longValue());
        assertEquals(Content.sha256("reel.mp4", size), got.get("sha256"));
        assertEquals(true, got.get("complete"));
        Map<String, Object> bigStatus = waitContainer(big);
        assertEquals("ERROR", bigStatus.get("status_code"));
        assertTrue(bigStatus.get("status").toString().startsWith(VideoFetch.TOO_LARGE), bigStatus.toString());
        Map<String, Object> cutStatus = waitContainer(cut);
        assertEquals("ERROR", cutStatus.get("status_code"));
        assertTrue(cutStatus.get("status").toString().startsWith(VideoFetch.NOT_FETCHED), cutStatus.toString());
        assertEquals(1_000_000L, ((Number) send("GET", "/mock/received?upload=" + cut, null).json().get("bytes")).longValue());
        assertEquals(200, send("POST", "/v27.0/1001/media_publish", map("creation_id", ok), BEARER, TOKEN).status);
        assertEquals(400, send("POST", "/v27.0/1001/media_publish", map("creation_id", big), BEARER, TOKEN).status);
    }

    private static Map<String, Object> waitContainer(String id) throws Exception {
        for (int i = 0; i < 100; i++) {
            Map<String, Object> s = send("GET", "/v27.0/" + id + "?fields=status_code,status", null, BEARER, TOKEN).json();
            if (!"IN_PROGRESS".equals(s.get("status_code"))) {
                return s;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("container " + id + " stayed IN_PROGRESS");
    }

    @Test
    void instagramContainerErrorAndExpiredNeverPublish() throws Exception {
        fault("platform", "instagram", "kind", "container", "nth", 1, "inProgress", 1, "final", "ERROR", "message", "Error: bad video");
        fault("platform", "instagram", "kind", "container", "nth", 2, "final", "EXPIRED");
        String a = (String) send("POST", "/v27.0/1001/media", map("image_url", "https://x.test/a.jpg"), BEARER, TOKEN).json().get("id");
        String b = (String) send("POST", "/v27.0/1001/media", map("image_url", "https://x.test/b.jpg"), BEARER, TOKEN).json().get("id");
        assertEquals("IN_PROGRESS", send("GET", "/v27.0/" + a + "?fields=status_code", null, BEARER, TOKEN).json().get("status_code"));
        Map<String, Object> err = send("GET", "/v27.0/" + a + "?fields=status_code,status", null, BEARER, TOKEN).json();
        assertEquals("ERROR", err.get("status_code"));
        assertEquals("Error: bad video", err.get("status"));
        assertEquals("EXPIRED", send("GET", "/v27.0/" + b + "?fields=status_code", null, BEARER, TOKEN).json().get("status_code"));
        assertEquals(400, send("POST", "/v27.0/1001/media_publish", map("creation_id", a), BEARER, TOKEN).status);
        assertEquals(400, send("POST", "/v27.0/1001/media_publish", map("creation_id", b), BEARER, TOKEN).status);
        assertEquals(0, ((Map<?, ?>) send("GET", "/mock/objects", null).json().get("instagram")).get("media") instanceof List<?> l ? l.size() : -1);
    }

    @Test
    void instagramCarouselAndValidation() throws Exception {
        assertEquals(400, send("POST", "/v27.0/1001/media", map("media_type", "REELS"), BEARER, TOKEN).status);
        assertEquals(400, send("POST", "/v27.0/1001/media", map("media_type", "STORIES", "image_url", "a", "video_url", "b"), BEARER, TOKEN).status);
        assertEquals(400, send("POST", "/v27.0/1001/media", map("image_url", "a")).status); // no token
        String i1 = (String) send("POST", "/v27.0/1001/media", map("is_carousel_item", true, "image_url", "https://x.test/1.jpg"), BEARER, TOKEN).json().get("id");
        String i2 = (String) send("POST", "/v27.0/1001/media", map("is_carousel_item", true, "media_type", "VIDEO", "video_url", "https://x.test/2.mp4"), BEARER, TOKEN).json().get("id");
        String parent = (String) send("POST", "/v27.0/1001/media", map("media_type", "CAROUSEL", "children", i1 + "," + i2, "caption", "c"), BEARER, TOKEN).json().get("id");
        String media = (String) send("POST", "/v27.0/1001/media_publish", map("creation_id", parent), BEARER, TOKEN).json().get("id");
        assertEquals("CAROUSEL_ALBUM", send("GET", "/v27.0/" + media + "?fields=media_type", null, BEARER, TOKEN).json().get("media_type"));
    }

    @Test
    void instagramListsMediaPageByPage() throws Exception {
        assertEquals(200, send("POST", "/mock/seed", map("platform", "instagram", "count", 60)).status);
        Map<String, Object> p1 = send("GET", "/v27.0/1001/media?fields=id,caption,permalink&limit=25", null, BEARER, TOKEN).json();
        assertEquals(25, Http.asList(p1.get("data")).size());
        Map<String, Object> paging = Http.asMap(p1.get("paging"));
        assertNotNull(paging.get("next"));
        String after = (String) Http.asMap(paging.get("cursors")).get("after");
        Map<String, Object> p2 = send("GET", "/v27.0/1001/media?fields=id&limit=25&after=" + after, null, BEARER, TOKEN).json();
        assertEquals(25, Http.asList(p2.get("data")).size());
        Map<String, Object> p3 = send("GET", "/v27.0/1001/media?fields=id&limit=25&after=" + Http.asMap(Http.asMap(p2.get("paging")).get("cursors")).get("after"), null, BEARER, TOKEN).json();
        assertEquals(10, Http.asList(p3.get("data")).size());
        assertNull(Http.asMap(p3.get("paging")).get("next"));
        assertEquals("seed post 60", Http.asMap(Http.asList(p1.get("data")).get(0)).get("caption")); // newest first
    }

    // ---- YouTube --------------------------------------------------------------------------------------------------

    static String ytStart(long size, Object body, String part) throws Exception {
        R r = send("POST", "/upload/youtube/v3/videos?uploadType=resumable&part=" + part, body, BEARER, TOKEN,
                "X-Upload-Content-Length", String.valueOf(size), "X-Upload-Content-Type", "video/mp4");
        assertEquals(200, r.status, r.text());
        String loc = r.header("Location");
        assertNotNull(loc);
        return loc;
    }

    static R ytPut(String url, byte[] data, long first, long size, String... extra) throws Exception {
        List<String> h = new ArrayList<>(List.of(BEARER, TOKEN));
        h.add("Content-Range");
        h.add(data.length == 0 ? "bytes */" + size : "bytes " + first + "-" + (first + data.length - 1) + "/" + size);
        h.addAll(List.of(extra));
        return sendRaw("PUT", url, data, "video/mp4", Duration.ofSeconds(30), h.toArray(new String[0]));
    }

    @Test
    void youtubeResumableUploadWithResumeAndCompletedAnswerRepeated() throws Exception {
        long size = 3 * 262144 + 1000;
        byte[] file = Content.bytes("clip.mp4", size, 0, (int) size);
        String url = ytStart(size, map("snippet", map("title", "T"), "status", map("privacyStatus", "private")), "snippet,status");
        assertTrue(url.startsWith(base + "/upload/youtube/v3/videos?uploadType=resumable&upload_id="));
        // first piece: 308 with Range
        R p1 = ytPut(url, java.util.Arrays.copyOfRange(file, 0, 262144), 0, size);
        assertEquals(308, p1.status);
        assertEquals("bytes=0-262143", p1.header("Range"));
        // status query
        R st = ytPut(url, new byte[0], 0, size);
        assertEquals(308, st.status);
        assertEquals("bytes=0-262143", st.header("Range"));
        // a piece that starts earlier than what the mock has: the overlap is skipped, the bytes stay right
        R p2 = ytPut(url, java.util.Arrays.copyOfRange(file, 0, 2 * 262144), 0, size);
        assertEquals(308, p2.status);
        assertEquals("bytes=0-524287", p2.header("Range"));
        // a gap is refused loudly
        assertEquals(400, ytPut(url, java.util.Arrays.copyOfRange(file, 3 * 262144, (int) size), 3 * 262144, size).status);
        // a piece of the wrong size is refused
        assertEquals(400, ytPut(url, java.util.Arrays.copyOfRange(file, 524288, 524288 + 1000), 524288, size).status);
        R last = ytPut(url, java.util.Arrays.copyOfRange(file, 524288, (int) size), 524288, size);
        assertEquals(201, last.status, last.text());
        String videoId = (String) last.json().get("id");
        // the finished upload answers again with the same video
        R again = ytPut(url, new byte[0], 0, size);
        assertEquals(201, again.status);
        assertEquals(videoId, again.json().get("id"));
        Map<String, Object> got = send("GET", "/mock/received?upload=" + enc(url), null).json();
        assertEquals(size, ((Number) got.get("bytes")).longValue());
        assertEquals(sha(file), got.get("sha256"));
        assertEquals(Content.sha256("clip.mp4", size), got.get("sha256"));
        assertEquals(262144L, ((Number) got.get("overlap_bytes")).longValue());
        assertEquals(1, callCount("youtube", "upload_start"));
        // the upload start kept the caller's fields
        assertEquals("T", Http.asMap(Http.asMap(calls("youtube", "upload_start").get(0).get("fields")).get("body")).get("snippet") instanceof Map<?, ?> m ? m.get("title") : null);
    }

    @Test
    void youtubeStartRefusesWhatWeMustRemove() throws Exception {
        R r = send("POST", "/upload/youtube/v3/videos?uploadType=resumable&part=snippet", map("snippet", map("title", "T"), "video_url", "https://x"),
                BEARER, TOKEN, "X-Upload-Content-Length", "1000");
        assertEquals(400, r.status);
        R r2 = send("POST", "/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status", map("snippet", map("title", "T")),
                BEARER, TOKEN, "X-Upload-Content-Length", "1000");
        assertEquals(400, r2.status);
    }

    @Test
    void youtubeProcessingThumbnailListUpdateDelete() throws Exception {
        fault("platform", "youtube", "kind", "processing", "count", 2, "final", "succeeded");
        long size = 300;
        byte[] file = Content.bytes("s.mp4", size, 0, 300);
        String url = ytStart(size, map("snippet", map("title", "My video"), "status", map("privacyStatus", "private")), "snippet,status");
        R done = ytPut(url, file, 0, size);
        assertEquals(201, done.status, done.text());
        String id = (String) done.json().get("id");
        String q = "/youtube/v3/videos?part=snippet,status,processingDetails&id=" + id;
        assertEquals("processing", status(q));
        assertEquals("processing", status(q));
        assertEquals("succeeded", status(q));
        byte[] pic = new byte[]{1, 2, 3};
        R th = sendRaw("POST", base + "/upload/youtube/v3/thumbnails/set?videoId=" + id, pic, "image/jpeg", Duration.ofSeconds(5), BEARER, TOKEN);
        assertEquals(200, th.status, th.text());
        assertEquals("succeeded", Http.asMap(calls("youtube", "thumbnail_set").get(0).get("fields")).get("processing_status_at_call"));
        assertEquals(sha(pic), send("GET", "/mock/received?upload=thumbnail-" + id, null).json().get("sha256"));
        // update: a part that is not in `part` is refused
        assertEquals(400, send("PUT", "/youtube/v3/videos?part=snippet", map("id", id, "snippet", map("title", "N", "categoryId", "22"), "status", map("privacyStatus", "public")), BEARER, TOKEN).status);
        R up = send("PUT", "/youtube/v3/videos?part=snippet,status", map("id", id, "snippet", map("title", "New", "categoryId", "22"), "status", map("privacyStatus", "public")), BEARER, TOKEN);
        assertEquals(200, up.status, up.text());
        assertEquals("New", Http.asMap(up.json().get("snippet")).get("title"));
        // channel and uploads list
        Map<String, Object> ch = send("GET", "/youtube/v3/channels?part=contentDetails&mine=true", null, BEARER, TOKEN).json();
        String uploads = (String) Http.asMap(Http.asMap(Http.asMap(Http.asList(ch.get("items")).get(0)).get("contentDetails")).get("relatedPlaylists")).get("uploads");
        send("POST", "/mock/seed", map("platform", "youtube", "count", 12));
        Map<String, Object> pg1 = send("GET", "/youtube/v3/playlistItems?part=snippet,status&playlistId=" + uploads + "&maxResults=5", null, BEARER, TOKEN).json();
        assertEquals(5, Http.asList(pg1.get("items")).size());
        String tok = (String) pg1.get("nextPageToken");
        Map<String, Object> pg2 = send("GET", "/youtube/v3/playlistItems?part=snippet&playlistId=" + uploads + "&maxResults=5&pageToken=" + tok, null, BEARER, TOKEN).json();
        assertEquals(5, Http.asList(pg2.get("items")).size());
        Map<String, Object> pg3 = send("GET", "/youtube/v3/playlistItems?part=snippet&playlistId=" + uploads + "&maxResults=5&pageToken=" + pg2.get("nextPageToken"), null, BEARER, TOKEN).json();
        assertEquals(3, Http.asList(pg3.get("items")).size()); // 12 seeded + 1 uploaded = 13
        assertNull(pg3.get("nextPageToken"));
        // delete
        assertEquals(204, send("DELETE", "/youtube/v3/videos?id=" + id, null, BEARER, TOKEN).status);
        assertEquals(404, send("DELETE", "/youtube/v3/videos?id=" + id, null, BEARER, TOKEN).status);
    }

    static String status(String path) throws Exception {
        Map<String, Object> item = Http.asMap(Http.asList(send("GET", path, null, BEARER, TOKEN).json().get("items")).get(0));
        return (String) Http.asMap(item.get("processingDetails")).get("processingStatus");
    }

    @Test
    void youtubeProcessingFailedShowsReason() throws Exception {
        fault("platform", "youtube", "kind", "processing", "count", 0, "final", "failed");
        String url = ytStart(100, map("snippet", map("title", "x")), "snippet");
        String id = (String) ytPut(url, new byte[100], 0, 100).json().get("id");
        Map<String, Object> item = Http.asMap(Http.asList(send("GET", "/youtube/v3/videos?part=status,processingDetails&id=" + id, null, BEARER, TOKEN).json().get("items")).get(0));
        assertEquals("failed", Http.asMap(item.get("status")).get("uploadStatus"));
        assertEquals("conversion", Http.asMap(item.get("status")).get("failureReason"));
    }

    @Test
    void youtubeDropKeepsHalfThenResumes() throws Exception {
        long size = 4 * 262144;
        byte[] file = Content.bytes("big.mp4", size, 0, (int) size);
        fault("platform", "youtube", "call", "upload_piece", "kind", "drop", "nth", 1);
        String url = ytStart(size, map("snippet", map("title", "x")), "snippet");
        assertThrows(IOException.class, () -> ytPut(url, java.util.Arrays.copyOfRange(file, 0, 2 * 262144), 0, size));
        R st = ytPut(url, new byte[0], 0, size);
        assertEquals(308, st.status);
        assertEquals("bytes=0-262143", st.header("Range")); // half of the piece was kept
        R rest = ytPut(url, java.util.Arrays.copyOfRange(file, 262144, (int) size), 262144, size);
        assertEquals(201, rest.status, rest.text());
        assertEquals(Content.sha256("big.mp4", size), send("GET", "/mock/received?upload=" + enc(url), null).json().get("sha256"));
    }

    // ---- LinkedIn -------------------------------------------------------------------------------------------------

    static final String[] LI = {BEARER, TOKEN, "Linkedin-Version", "202611", "X-Restli-Protocol-Version", "2.0.0"};

    static String[] li(String... extra) {
        String[] all = java.util.Arrays.copyOf(LI, LI.length + extra.length);
        System.arraycopy(extra, 0, all, LI.length, extra.length);
        return all;
    }

    @Test
    void linkedinImagePostGetChangeDelete() throws Exception {
        R init = send("POST", "/rest/images?action=initializeUpload", map("initializeUploadRequest", map("owner", "urn:li:person:abc")), LI);
        assertEquals(200, init.status, init.text());
        Map<String, Object> v = Http.asMap(init.json().get("value"));
        String urn = (String) v.get("image");
        assertTrue(urn.startsWith("urn:li:image:"));
        // no headers: refused
        assertEquals(400, send("POST", "/rest/images?action=initializeUpload", map("initializeUploadRequest", map("owner", "urn:li:person:abc")), BEARER, TOKEN).status);
        // posting before the file arrives is refused
        Map<String, Object> post = map("author", "urn:li:person:abc", "commentary", "hello", "visibility", "PUBLIC", "lifecycleState", "PUBLISHED",
                "content", map("media", map("id", urn, "altText", "a")));
        assertEquals(422, send("POST", "/rest/posts", post, LI).status);
        byte[] img = Content.bytes("i.jpg", 500, 0, 500);
        assertEquals(201, sendRaw("PUT", (String) v.get("uploadUrl"), img, "application/octet-stream", Duration.ofSeconds(5), BEARER, TOKEN).status);
        R created = send("POST", "/rest/posts", post, LI);
        assertEquals(201, created.status, created.text());
        String postUrn = created.header("x-restli-id");
        assertTrue(postUrn.startsWith("urn:li:share:"));
        assertEquals(sha(img), send("GET", "/mock/received?upload=" + enc((String) v.get("uploadUrl")), null).json().get("sha256"));
        String enc = postUrn.replace(":", "%3A");
        assertEquals("hello", send("GET", "/rest/posts/" + enc, null, LI).json().get("commentary"));
        assertEquals(400, send("POST", "/rest/posts/" + enc, map("patch", map("$set", map("commentary", "x"))), LI).status); // no X-RestLi-Method
        assertEquals(204, send("POST", "/rest/posts/" + enc, map("patch", map("$set", map("commentary", "new"))), li("X-RestLi-Method", "PARTIAL_UPDATE")).status);
        assertEquals(400, send("POST", "/rest/posts/" + enc, map("patch", map("$set", map("content", "x"))), li("X-RestLi-Method", "PARTIAL_UPDATE")).status);
        assertEquals("new", send("GET", "/rest/posts/" + enc, null, LI).json().get("commentary"));
        assertEquals(204, send("DELETE", "/rest/posts/" + enc, null, li("X-RestLi-Method", "DELETE")).status);
        assertEquals(204, send("DELETE", "/rest/posts/" + enc, null, li("X-RestLi-Method", "DELETE")).status);
        assertEquals(404, send("GET", "/rest/posts/" + enc, null, LI).status);
        // link fields must have been removed
        assertEquals(422, send("POST", "/rest/posts", map("author", "urn:li:person:abc", "lifecycleState", "PUBLISHED", "image_url", "x"), LI).status);
        // a text post needs no file
        assertEquals(201, send("POST", "/rest/posts", map("author", "urn:li:person:abc", "commentary", "t", "lifecycleState", "PUBLISHED"), LI).status);
    }

    @Test
    void linkedinVideoPartsEtagsFinalizeProcessingAndPost() throws Exception {
        fault("platform", "linkedin", "kind", "processing", "count", 2, "final", "AVAILABLE");
        long size = 9 * 1024 * 1024 + 123;
        R init = send("POST", "/rest/videos?action=initializeUpload", map("initializeUploadRequest",
                map("owner", "urn:li:person:abc", "fileSizeBytes", size, "uploadThumbnail", true, "uploadCaptions", true)), LI);
        assertEquals(200, init.status, init.text());
        Map<String, Object> v = Http.asMap(init.json().get("value"));
        String urn = (String) v.get("video");
        List<Object> parts = Http.asList(v.get("uploadInstructions"));
        assertEquals(3, parts.size());
        assertEquals(0L, ((Number) Http.asMap(parts.get(0)).get("firstByte")).longValue());
        assertEquals(4194303L, ((Number) Http.asMap(parts.get(0)).get("lastByte")).longValue());
        assertNotNull(v.get("thumbnailUploadUrl"));
        assertNotNull(v.get("captionsUploadUrl"));
        byte[] file = Content.bytes("v.mp4", size, 0, (int) size);
        List<Object> etags = new ArrayList<>();
        // part 2 first would be out of order; send in order, and repeat part 1 (a replica resumed)
        for (int i = 0; i < parts.size(); i++) {
            Map<String, Object> p = Http.asMap(parts.get(i));
            byte[] data = java.util.Arrays.copyOfRange(file, ((Number) p.get("firstByte")).intValue(), ((Number) p.get("lastByte")).intValue() + 1);
            R put = sendRaw("PUT", (String) p.get("uploadUrl"), data, "application/octet-stream", Duration.ofSeconds(30));
            assertEquals(200, put.status, put.text());
            etags.add(put.header("ETag"));
            if (i == 1) {
                assertEquals(put.header("ETag"), sendRaw("PUT", (String) p.get("uploadUrl"), data, "application/octet-stream", Duration.ofSeconds(30)).header("ETag"));
            }
        }
        // a part of the wrong size is refused
        assertEquals(400, sendRaw("PUT", (String) Http.asMap(parts.get(0)).get("uploadUrl"), new byte[10], "application/octet-stream", Duration.ofSeconds(5)).status);
        assertEquals(201, sendRaw("PUT", (String) v.get("thumbnailUploadUrl"), new byte[]{9, 9}, "application/octet-stream", Duration.ofSeconds(5), "media-type-family", "STILLIMAGE").status);
        assertEquals(400, sendRaw("PUT", (String) v.get("thumbnailUploadUrl"), new byte[]{9, 9}, "application/octet-stream", Duration.ofSeconds(5)).status);
        assertEquals(201, sendRaw("POST", (String) v.get("captionsUploadUrl"), "x".getBytes(), "multipart/form-data; boundary=b", Duration.ofSeconds(5)).status);
        // wrong ETag order is refused
        List<Object> swapped = new ArrayList<>(etags);
        java.util.Collections.swap(swapped, 0, 1);
        assertEquals(400, send("POST", "/rest/videos?action=finalizeUpload", map("finalizeUploadRequest", map("video", urn, "uploadToken", "", "uploadedPartIds", swapped)), LI).status);
        Map<String, Object> post = map("author", "urn:li:person:abc", "commentary", "v", "lifecycleState", "PUBLISHED", "content", map("media", map("id", urn, "title", "t")));
        assertEquals("WAITING_UPLOAD", send("GET", "/rest/videos/" + urn.replace(":", "%3A"), null, LI).json().get("status"));
        assertEquals(200, send("POST", "/rest/videos?action=finalizeUpload", map("finalizeUploadRequest", map("video", urn, "uploadToken", "", "uploadedPartIds", etags)), LI).status);
        assertEquals(422, send("POST", "/rest/posts", post, LI).status); // not AVAILABLE yet
        String s = urn.replace(":", "%3A");
        assertEquals("PROCESSING", send("GET", "/rest/videos/" + s, null, LI).json().get("status"));
        assertEquals("PROCESSING", send("GET", "/rest/videos/" + s, null, LI).json().get("status"));
        assertEquals("AVAILABLE", send("GET", "/rest/videos/" + s, null, LI).json().get("status"));
        assertEquals(201, send("POST", "/rest/posts", post, LI).status);
        Map<String, Object> got = send("GET", "/mock/received?video=" + urn, null).json();
        assertEquals(size, ((Number) got.get("bytes")).longValue());
        assertEquals(Content.sha256("v.mp4", size), got.get("sha256"));
        assertEquals(false, got.get("out_of_order"));
        assertEquals(1, callCount("linkedin", "post_create") - 1); // the 422 attempt is logged too
    }

    @Test
    void linkedinProcessingFailed() throws Exception {
        fault("platform", "linkedin", "kind", "processing", "count", 1, "final", "PROCESSING_FAILED");
        R init = send("POST", "/rest/videos?action=initializeUpload", map("initializeUploadRequest", map("owner", "urn:li:person:abc", "fileSizeBytes", 10)), LI);
        Map<String, Object> v = Http.asMap(init.json().get("value"));
        String urn = (String) v.get("video");
        R put = sendRaw("PUT", (String) Http.asMap(Http.asList(v.get("uploadInstructions")).get(0)).get("uploadUrl"), new byte[10], "application/octet-stream", Duration.ofSeconds(5));
        send("POST", "/rest/videos?action=finalizeUpload", map("finalizeUploadRequest", map("video", urn, "uploadToken", "", "uploadedPartIds", Http.list(put.header("ETag")))), LI);
        assertEquals("PROCESSING", send("GET", "/rest/videos/" + urn.replace(":", "%3A"), null, LI).json().get("status"));
        Map<String, Object> failed = send("GET", "/rest/videos/" + urn.replace(":", "%3A"), null, LI).json();
        assertEquals("PROCESSING_FAILED", failed.get("status"));
        assertNotNull(failed.get("processingFailureReason"));
    }

    // ---- faults ---------------------------------------------------------------------------------------------------

    @Test
    void failFaultHitsTheNthCallOnlyAndTimesRepeats() throws Exception {
        fault("platform", "instagram", "call", "create_container", "kind", "fail", "status", 503, "nth", 2, "times", 2);
        Map<String, Object> body = map("image_url", "https://x.test/a.jpg");
        assertEquals(200, send("POST", "/v27.0/1001/media", body, BEARER, TOKEN).status);
        assertEquals(503, send("POST", "/v27.0/1001/media", body, BEARER, TOKEN).status);
        assertEquals(503, send("POST", "/v27.0/1001/media", body, BEARER, TOKEN).status);
        assertEquals(200, send("POST", "/v27.0/1001/media", body, BEARER, TOKEN).status);
        // a failed call did no work: two containers exist, not four
        assertEquals(2, Http.asList(Http.asMap(send("GET", "/mock/objects", null).json().get("instagram")).get("containers")).size());
        assertEquals(4, callCount("instagram", "create_container"));
        assertEquals("fail", calls("instagram", "create_container").get(1).get("fault"));
        // bad fault specs are refused with the valid names
        assertEquals(400, send("POST", "/mock/faults", map("platform", "instagram", "call", "nope", "kind", "fail")).status);
        assertEquals(400, send("POST", "/mock/faults", map("platform", "instagram", "call", "create_container", "kind", "explode")).status);
    }

    @Test
    void timeoutNeverAnswersUntilReset() throws Exception {
        fault("platform", "instagram", "call", "media_publish", "kind", "timeout");
        long t0 = System.currentTimeMillis();
        assertThrows(java.net.http.HttpTimeoutException.class, () -> sendRaw("POST", base + "/v27.0/1001/media_publish",
                "{\"creation_id\":\"x\"}".getBytes(), "application/json", Duration.ofSeconds(2), BEARER, TOKEN));
        assertTrue(System.currentTimeMillis() - t0 >= 1900);
        assertEquals(1, callCount("instagram", "media_publish"));
    }

    @Test
    void dropClosesTheConnectionAfterReadingTheRequest() throws Exception {
        fault("platform", "linkedin", "call", "post_create", "kind", "drop");
        assertThrows(IOException.class, () -> send("POST", "/rest/posts", map("author", "urn:li:person:a", "lifecycleState", "PUBLISHED"), LI));
        assertEquals(1, callCount("linkedin", "post_create"));
        assertEquals(0, Http.asList(Http.asMap(send("GET", "/mock/objects", null).json().get("linkedin")).get("posts")).size());
        // the next call works on a new connection
        assertEquals(201, send("POST", "/rest/posts", map("author", "urn:li:person:a", "lifecycleState", "PUBLISHED"), LI).status);
    }

    @Test
    void completeThenHoldDoesTheWorkThenWaitsForRelease() throws Exception {
        fault("platform", "linkedin", "call", "post_create", "kind", "complete-then-hold");
        CompletableFuture<R> answer = CompletableFuture.supplyAsync(() -> {
            try {
                return send("POST", "/rest/posts", map("author", "urn:li:person:a", "commentary", "held", "lifecycleState", "PUBLISHED"), LI);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline && ((Number) send("GET", "/mock/calls", null).json().get("held")).intValue() == 0) {
            Thread.sleep(50);
        }
        assertEquals(1, ((Number) send("GET", "/mock/calls", null).json().get("held")).intValue());
        assertFalse(answer.isDone());
        // the post exists while the answer is held
        assertEquals(1, Http.asList(Http.asMap(send("GET", "/mock/objects", null).json().get("linkedin")).get("posts")).size());
        assertEquals(true, calls("linkedin", "post_create").get(0).get("held"));
        assertEquals(1, ((Number) send("POST", "/mock/release", null).json().get("released")).intValue());
        R r = answer.get(10, TimeUnit.SECONDS);
        assertEquals(201, r.status);
        assertNotNull(r.header("x-restli-id"));
        assertEquals(0, ((Number) send("GET", "/mock/calls", null).json().get("held")).intValue());
    }

    @Test
    void slowAnswersAfterTheDelayWithTheWorkDone() throws Exception {
        fault("platform", "instagram", "call", "create_container", "kind", "slow", "ms", 800);
        long t0 = System.currentTimeMillis();
        R r = send("POST", "/v27.0/1001/media", map("image_url", "https://x.test/a.jpg"), BEARER, TOKEN);
        assertEquals(200, r.status);
        assertTrue(System.currentTimeMillis() - t0 >= 750, "took " + (System.currentTimeMillis() - t0));
    }

    @Test
    void youtubeCompleteThenHoldOnTheLastPieceMakesTheVideoOnce() throws Exception {
        fault("platform", "youtube", "call", "upload_piece", "kind", "complete-then-hold", "complete", true);
        String url = ytStart(300, map("snippet", map("title", "x")), "snippet");
        CompletableFuture<R> answer = CompletableFuture.supplyAsync(() -> {
            try {
                return ytPut(url, new byte[300], 0, 300);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline && ((Number) send("GET", "/mock/calls", null).json().get("held")).intValue() == 0) {
            Thread.sleep(50);
        }
        // another replica asks and gets the video of the held, finished upload
        R again = ytPut(url, new byte[0], 0, 300);
        assertEquals(201, again.status);
        send("POST", "/mock/release", null);
        assertEquals(again.json().get("id"), answer.get(10, TimeUnit.SECONDS).json().get("id"));
        assertEquals(1, Http.asList(Http.asMap(send("GET", "/mock/objects", null).json().get("youtube")).get("videos")).size());
    }

    // ---- files ----------------------------------------------------------------------------------------------------

    @Test
    void fileHostModes() throws Exception {
        long size = 1_000_000;
        byte[] whole = Content.bytes("f.mp4", size, 0, (int) size);
        String sha = Content.sha256("f.mp4", size);
        assertEquals(sha, send("GET", "/mock/file-sha256?name=f.mp4&size=" + size, null).json().get("sha256"));
        assertEquals(sha, sha(whole));

        R range = sendRaw("GET", base + "/files/range/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(10), "Range", "bytes=100-199");
        assertEquals(206, range.status);
        assertEquals("bytes 100-199/" + size, range.header("Content-Range"));
        assertEquals(100, range.body.length);
        assertEquals(sha(java.util.Arrays.copyOfRange(whole, 100, 200)), sha(range.body));
        assertEquals(size, Long.parseLong(sendRaw("HEAD", base + "/files/range/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(5)).header("Content-Length")));
        assertEquals(sha, sha(sendRaw("GET", base + "/files/range/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(10)).body));
        assertEquals(sha(java.util.Arrays.copyOfRange(whole, (int) size - 50, (int) size)),
                sha(sendRaw("GET", base + "/files/range/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(10), "Range", "bytes=-50").body));
        assertEquals(416, sendRaw("GET", base + "/files/range/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(10), "Range", "bytes=" + size + "-").status);

        R noRange = sendRaw("GET", base + "/files/no-range/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(10), "Range", "bytes=0-9");
        assertEquals(200, noRange.status);
        assertEquals(size, noRange.body.length);
        assertEquals(sha, sha(noRange.body));

        assertEquals(403, sendRaw("HEAD", base + "/files/get-only/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(5)).status);
        R getOnly = sendRaw("GET", base + "/files/get-only/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(10), "Range", "bytes=0-9");
        assertEquals(206, getOnly.status);

        R noSize = sendRaw("GET", base + "/files/no-size/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(10));
        assertEquals(200, noSize.status);
        assertNull(noSize.header("Content-Length"));
        assertEquals("chunked", noSize.header("Transfer-Encoding"));
        assertEquals(sha, sha(noSize.body));
        assertNull(sendRaw("HEAD", base + "/files/no-size/f.mp4?size=" + size, new byte[0], null, Duration.ofSeconds(5)).header("Content-Length"));

        // a slow host: pauses between chunks, bytes still right
        long t0 = System.currentTimeMillis();
        R slow = sendRaw("GET", base + "/files/range/f.mp4?size=200000&pauseMs=100&chunk=50000", new byte[0], null, Duration.ofSeconds(10));
        assertTrue(System.currentTimeMillis() - t0 >= 250);
        assertEquals(Content.sha256("f.mp4", 200000), sha(slow.body));
        assertEquals(404, send("GET", "/files/weird/f.mp4?size=10", null).status);
        assertTrue(callCount("files", "file_get") >= 5);
        assertEquals(2, callCount("files", "file_head") - 1); // range HEAD, no-size HEAD; the refused get-only HEAD also counts
    }

    @Test
    void aLargeUploadIsCountedAndHashed() throws Exception {
        long size = 40L * 1024 * 1024;
        byte[] file = Content.bytes("large.mp4", size, 0, (int) size);
        int piece = 32 * 1024 * 1024;
        String url = ytStart(size, map("snippet", map("title", "large")), "snippet");
        assertEquals(308, ytPut(url, java.util.Arrays.copyOfRange(file, 0, piece), 0, size).status);
        assertEquals(201, ytPut(url, java.util.Arrays.copyOfRange(file, piece, (int) size), piece, size).status);
        Map<String, Object> got = send("GET", "/mock/received?upload=" + enc(url), null).json();
        assertEquals(size, ((Number) got.get("bytes")).longValue());
        assertEquals(Content.sha256("large.mp4", size), got.get("sha256"));
    }

    @Test
    void resetClearsEverythingAndReleasesHolds() throws Exception {
        send("POST", "/v27.0/1001/media", map("image_url", "https://x.test/a.jpg"), BEARER, TOKEN);
        fault("platform", "youtube", "call", "channels", "kind", "fail");
        assertEquals(1, ((Number) send("GET", "/mock/calls", null).json().get("total")).intValue());
        send("POST", "/mock/reset", null);
        Map<String, Object> after = send("GET", "/mock/calls", null).json();
        assertEquals(0, ((Number) after.get("total")).intValue());
        assertEquals(0, Http.asList(send("GET", "/mock/faults", null).json().get("faults")).size());
        assertEquals(0, Http.asList(Http.asMap(send("GET", "/mock/objects", null).json().get("instagram")).get("containers")).size());
    }
}
