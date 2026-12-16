package com.socialpublisher.cloud.api;

/** A platform refused or failed a call. */
public class PlatformCallException extends RuntimeException {
    public PlatformCallException(String message, Throwable cause) {
        super(message, cause);
    }
}
