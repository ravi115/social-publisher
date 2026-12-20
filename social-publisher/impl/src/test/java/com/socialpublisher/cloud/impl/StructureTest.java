package com.socialpublisher.cloud.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Rules about how the code is put together, checked on the sources. */
class StructureTest {
    private static final Path MAIN = Path.of("src/main/java/com/socialpublisher/cloud/impl");

    @Test
    void theUploadWorkerKnowsNoPlatform() throws IOException {
        List<String> imports = Files.readAllLines(MAIN.resolve("upload/UploadWorker.java")).stream()
                .filter(l -> l.startsWith("import ")).toList();
        assertThat(imports).noneMatch(l -> l.contains(".impl.instagram.") || l.contains(".impl.youtube.")
                || l.contains(".impl.linkedin.") || l.contains(".impl.client."));
        assertThat(Files.readString(MAIN.resolve("upload/UploadWorker.java"))).doesNotContain("Instagram")
                .doesNotContain("YouTube").doesNotContain("LinkedIn");
    }

    @Test
    void oneConnectionPoolIsBuiltAndEveryCallerTakesIt() throws IOException {
        try (Stream<Path> files = Files.walk(MAIN)) {
            List<Path> sources = files.filter(p -> p.toString().endsWith(".java")).toList();
            List<String> builders = sources.stream()
                    .filter(p -> !p.endsWith("config/HttpClientConfig.java"))
                    .filter(p -> contains(p, "HttpClients.custom", "HttpClients.create", "HttpClient.newBuilder",
                            "new RestTemplate", "RestClient.builder", "new HttpComponentsClientHttpRequestFactory()"))
                    .map(Path::toString).toList();
            // The only other place that builds a RestClient is the factory, and it builds both from the one pool it is given.
            assertThat(builders).allMatch(p -> p.endsWith("client/PlatformClientFactory.java"));
            String factory = read(MAIN.resolve("client/PlatformClientFactory.java"));
            assertThat(factory).contains("new HttpComponentsClientHttpRequestFactory(pool)");
            assertThat(count(factory, "HttpComponentsClientHttpRequestFactory(")).isEqualTo(1);
            assertThat(read(MAIN.resolve("config/HttpClientConfig.java"))).contains("@Bean");
            assertThat(count(read(MAIN.resolve("config/HttpClientConfig.java")), "@Bean")).isEqualTo(1);
        }
    }

    private static boolean contains(Path p, String... needles) {
        String s = read(p);
        for (String n : needles) {
            if (s.contains(n)) {
                return true;
            }
        }
        return false;
    }

    private static String read(Path p) {
        try {
            return Files.readString(p);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int count(String s, String needle) {
        return s.split(java.util.regex.Pattern.quote(needle), -1).length - 1;
    }
}
