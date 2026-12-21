package com.socialpublisher.cloud.rest;

import com.socialpublisher.cloud.api.ConflictException;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformUnavailableException;
import com.socialpublisher.cloud.api.upload.UploadError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/** The one place that turns a failure of a service call into the error body, for REST and for MCP alike. */
public final class ProblemMapper {
    public static final String UNEXPECTED =
            "Something went wrong. Please contact social publisher at social-publisher@gmail.com";
    private static final Logger log = LoggerFactory.getLogger(ProblemMapper.class);

    private ProblemMapper() {
    }

    public static ProblemDetail of(Throwable e) {
        if (e instanceof InvalidRequestException) {
            return plain(HttpStatus.BAD_REQUEST, e);
        }
        if (e instanceof NotFoundException) {
            return plain(HttpStatus.NOT_FOUND, e);
        }
        if (e instanceof ConflictException) {
            return plain(HttpStatus.CONFLICT, e);
        }
        if (e instanceof PlatformUnavailableException) {
            return plain(HttpStatus.SERVICE_UNAVAILABLE, e);
        }
        if (e instanceof PlatformCallException call) {
            return platformCall(call);
        }
        log.error("Unexpected error", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED);
    }

    /** A single call to a platform (get, list, change, delete) that the platform refused or did not answer. */
    private static ProblemDetail platformCall(PlatformCallException e) {
        log.warn("Platform call failed", e);
        UploadError error = UploadError.of(e);
        // A platform refusal (4xx) goes back with the platform's own status; no answer or a platform 5xx is 502.
        int own = e.platformStatus();
        HttpStatusCode status = own >= 400 && own < 500 && own != 429 ? HttpStatusCode.valueOf(own) : HttpStatus.BAD_GATEWAY;
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, error.detail());
        problem.setProperty("source", error.source().name());
        if (error.status() > 0) {
            problem.setProperty("platform_status", error.status());
        }
        if (!error.platformError().isEmpty()) {
            problem.setProperty("platform_error", error.platformError());
        }
        return problem;
    }

    private static ProblemDetail plain(HttpStatus status, Throwable e) {
        log.warn("Request failed with {}", status.value(), e);
        return ProblemDetail.forStatusAndDetail(status, e.getMessage());
    }
}
