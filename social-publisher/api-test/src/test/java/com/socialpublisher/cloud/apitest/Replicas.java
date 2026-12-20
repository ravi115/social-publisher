package com.socialpublisher.cloud.apitest;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minidev.json.JSONValue;

/**
 * What the replica features need beyond plain requests: docker on the replica containers, many uploads sent at
 * once, waiting for many uploads, and reading the mock's call log for steps of one account that overlap.
 */
public final class Replicas {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final List<String> FINAL = List.of("PUBLISHED", "FAILED");

    private Replicas() {
    }

    /** Runs docker with these space-separated arguments and returns what it printed; fails on a non-zero exit. */
    public static String docker(String args) {
        List<String> cmd = new ArrayList<>();
        cmd.add("docker");
        Collections.addAll(cmd, args.trim().split("\\s+"));
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            int rc = p.waitFor();
            if (rc != 0) {
                throw new IllegalStateException(String.join(" ", cmd) + " exited " + rc + ": " + out.strip());
            }
            return out.strip();
        } catch (IOException e) {
            throw new IllegalStateException("docker could not be run", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
    }

    /** running, paused, exited, ... */
    public static String state(String container) {
        return docker("inspect -f {{.State.Status}} " + container);
    }

    /** Brings a replica back to running, whatever it was left in (a failed scenario may leave one paused or stopped). */
    public static void restore(String container) {
        switch (state(container)) {
            case "paused" -> docker("unpause " + container);
            case "running" -> {
            }
            default -> docker("start " + container);
        }
    }

    /** Waits until the replica answers its health check. */
    public static void healthy(String baseUrl, int seconds) {
        long until = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < until) {
            try {
                HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health"))
                        .timeout(Duration.ofSeconds(3)).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() == 200) {
                    return;
                }
            } catch (IOException e) {
                // not up yet
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            sleep(500);
        }
        throw new IllegalStateException(baseUrl + " did not become healthy in " + seconds + " s");
    }

    /** Lines "Upload <id> <platform> <from> -> <to> in <n> ms" the container logged: the steps it ran. */
    public static int steps(String container) {
        String log = docker("logs " + container);
        int n = 0;
        for (String line : log.split("\n")) {
            if (line.contains(" -> ") && line.contains("Upload ")) {
                n++;
            }
        }
        return n;
    }

    /**
     * Sends every upload at once, from many threads. Each item: url (a replica), account, path (such as
     * linkedin/texts), body. Returns each with its HTTP status and upload_id.
     */
    public static List<Map<String, Object>> send(List<Map<String, Object>> items, String apiKey, int threads) {
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, threads));
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<Map<String, Object>>> futures = new ArrayList<>();
            for (Map<String, Object> item : items) {
                futures.add(pool.submit(() -> {
                    go.await();
                    String url = item.get("url") + "/api/accounts/" + item.get("account") + "/" + item.get("path");
                    HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60))
                            .header("X-API-Key", apiKey).header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(JSONValue.toJSONString(item.get("body")))).build();
                    HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                    Map<String, Object> out = new LinkedHashMap<>(item);
                    out.put("status", r.statusCode());
                    Object parsed = JSONValue.parse(r.body());
                    out.put("upload_id", parsed instanceof Map<?, ?> m ? m.get("upload_id") : null);
                    return out;
                }));
            }
            go.countDown();
            List<Map<String, Object>> out = new ArrayList<>();
            for (Future<Map<String, Object>> f : futures) {
                out.add(f.get());
            }
            return out;
        } catch (Exception e) {
            throw new IllegalStateException("sending the uploads failed", e);
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * Waits until every upload of these accounts is PUBLISHED or FAILED, reading each account's list from the
     * replicas in turn. Returns done, elapsed_ms, the count per status, and the uploads that did not publish.
     */
    public static Map<String, Object> await(List<String> urls, List<String> accounts, int expected, String apiKey,
                                            int seconds) {
        long start = System.currentTimeMillis();
        long until = start + seconds * 1000L;
        int turn = 0;
        Map<String, Object> result = new LinkedHashMap<>();
        while (true) {
            Map<String, Integer> counts = new TreeMap<>();
            List<Object> notPublished = new ArrayList<>();
            int finished = 0;
            for (String account : accounts) {
                String url = urls.get(turn++ % urls.size()) + "/api/accounts/" + account + "/uploads?size=200";
                Map<?, ?> page = getJson(url, apiKey);
                for (Object o : (List<?>) page.get("items")) {
                    Map<?, ?> u = (Map<?, ?>) o;
                    String status = String.valueOf(u.get("status"));
                    counts.merge(status, 1, Integer::sum);
                    if (FINAL.contains(status)) {
                        finished++;
                    }
                    if (!"PUBLISHED".equals(status)) {
                        notPublished.add(u);
                    }
                }
            }
            boolean done = finished >= expected;
            if (done || System.currentTimeMillis() > until) {
                result.put("done", done);
                result.put("elapsed_ms", System.currentTimeMillis() - start);
                result.put("counts", counts);
                result.put("not_published", notPublished.size() > 20 ? notPublished.subList(0, 20) : notPublished);
                return result;
            }
            sleep(500);
        }
    }

    /**
     * Calls of one account that overlap in time. The account is the bearer token (each test account has its own);
     * calls without a token (the file host) are left out. A call still open counts as ending now.
     */
    public static List<Map<String, Object>> overlaps(List<Map<String, Object>> calls) {
        Map<String, List<Map<String, Object>>> byToken = new HashMap<>();
        for (Map<String, Object> c : calls) {
            Object token = c.get("token");
            if (token != null) {
                byToken.computeIfAbsent(token.toString(), k -> new ArrayList<>()).add(c);
            }
        }
        List<Map<String, Object>> found = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (List<Map<String, Object>> list : byToken.values()) {
            list.sort(Comparator.comparingLong(c -> num(c.get("at"))));
            Map<String, Object> open = null;
            long openEnd = Long.MIN_VALUE;
            for (Map<String, Object> c : list) {
                long at = num(c.get("at"));
                long end = num(c.get("end")) == 0 ? now : num(c.get("end"));
                if (open != null && at < openEnd) {
                    found.add(Map.of("first", brief(open), "second", brief(c)));
                }
                if (end > openEnd) {
                    open = c;
                    openEnd = end;
                }
            }
        }
        return found;
    }

    private static Map<String, Object> brief(Map<String, Object> c) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : List.of("seq", "platform", "call", "at", "end", "path")) {
            m.put(k, c.get(k));
        }
        return m;
    }

    /** GET of a mock control path (no key), parsed. */
    public static Object mock(String url) {
        return getJson(url, null);
    }

    /** Adds a line to build/replicas-report.txt (timings and counts of the run). */
    public static void note(String line) {
        try {
            java.nio.file.Path p = java.nio.file.Path.of("build", "replicas-report.txt");
            java.nio.file.Files.createDirectories(p.getParent());
            java.nio.file.Files.writeString(p, java.time.Instant.now() + " " + line + "\n", StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("could not write the report", e);
        }
    }

    public static long now() {
        return System.currentTimeMillis();
    }

    public static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Map<?, ?> getJson(String url, String apiKey) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).GET();
            if (apiKey != null) {
                b.header("X-API-Key", apiKey);
            }
            HttpResponse<String> r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) {
                throw new IllegalStateException("GET " + url + " answered " + r.statusCode() + ": " + r.body());
            }
            return (Map<?, ?>) JSONValue.parse(r.body());
        } catch (IOException e) {
            throw new IllegalStateException("GET " + url + " failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
    }

    private static long num(Object o) {
        return o instanceof Number n ? n.longValue() : o == null ? 0 : Long.parseLong(o.toString());
    }
}
