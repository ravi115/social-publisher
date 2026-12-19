package com.socialpublisher.cloud.api.instagram;

/** The status_code of a container: IN_PROGRESS, FINISHED, ERROR, EXPIRED or PUBLISHED. */
public record ContainerStatus(String code, String detail) {
    public boolean inProgress() {
        return "IN_PROGRESS".equals(code);
    }

    public boolean finished() {
        return "FINISHED".equals(code);
    }

    public boolean published() {
        return "PUBLISHED".equals(code);
    }
}
