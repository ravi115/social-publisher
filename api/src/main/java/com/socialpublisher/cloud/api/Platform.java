package com.socialpublisher.cloud.api;

import java.util.Locale;

public enum Platform {
    YOUTUBE, LINKEDIN, INSTAGRAM;

    public String slug() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Platform from(String slug) {
        return valueOf(slug.toUpperCase(Locale.ROOT));
    }
}
