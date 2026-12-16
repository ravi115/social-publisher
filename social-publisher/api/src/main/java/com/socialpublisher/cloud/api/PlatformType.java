package com.socialpublisher.cloud.api;

/** A platform this application supports. */
public enum PlatformType {
    YOUTUBE, LINKEDIN, INSTAGRAM;

    /** Lookup that ignores case. */
    public static PlatformType from(String name) {
        for (PlatformType type : values()) {
            if (type.name().equalsIgnoreCase(name)) {
                return type;
            }
        }
        throw new InvalidRequestException("Invalid platform type");
    }
}
