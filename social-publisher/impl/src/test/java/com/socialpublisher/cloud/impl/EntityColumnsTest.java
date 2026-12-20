package com.socialpublisher.cloud.impl;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.hibernate.Length;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.junit.jupiter.api.Test;

/**
 * MySQL sizes a text column from its length, and the default (255) gives a column far too small for a token, a signed link
 * or a request. Every long-text column must say so. H2 and PostgreSQL hide the mistake.
 */
class EntityColumnsTest {
    @Test
    void everyLongTextColumnHasTheLongLength() throws Exception {
        List<String> wrong = new ArrayList<>();
        Path root = Path.of("src/main/java");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(f -> f.toString().endsWith("Entity.java")).toList()) {
                String name = root.relativize(p).toString().replace('/', '.').replaceFirst("\\.java$", "");
                Class<?> c = Class.forName(name);
                if (c.getAnnotation(Entity.class) == null) {
                    continue;
                }
                for (Field f : c.getDeclaredFields()) {
                    JdbcTypeCode t = f.getAnnotation(JdbcTypeCode.class);
                    Column col = f.getAnnotation(Column.class);
                    if (t != null && t.value() == SqlTypes.LONG32VARCHAR && (col == null || col.length() != Length.LONG32)) {
                        wrong.add(c.getSimpleName() + "." + f.getName());
                    }
                }
            }
        }
        assertThat(wrong).isEmpty();
    }
}
