package com.socialpublisher.cloud.rest;

import com.socialpublisher.cloud.api.ConflictException;
import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.NotFoundException;
import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.upload.UploadError;
import com.socialpublisher.cloud.api.PlatformUnavailableException;
import com.socialpublisher.cloud.rest.base.model.Platform;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.exc.ValueInstantiationException;

@RestControllerAdvice
public class ApiErrors extends ResponseEntityExceptionHandler {
    static final String UNEXPECTED =
            "Something went wrong. Please contact social publisher at social-publisher@gmail.com";
    private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(InvalidRequestException.class)
    ProblemDetail badRequest(InvalidRequestException e) {
        return problem(HttpStatus.BAD_REQUEST, e);
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, e);
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException e) {
        return problem(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(PlatformUnavailableException.class)
    ProblemDetail unavailable(PlatformUnavailableException e) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, e);
    }

    /** A single call to a platform (get, list, change, delete) that the platform refused or did not answer. */
    @ExceptionHandler(PlatformCallException.class)
    ProblemDetail platformCall(PlatformCallException e) {
        log.warn("Platform call failed", e);
        UploadError error = UploadError.of(e);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, error.detail());
        problem.setProperty("source", error.source().name());
        if (error.status() > 0) {
            problem.setProperty("platform_status", error.status());
        }
        if (!error.platformError().isEmpty()) {
            problem.setProperty("platform_error", error.platformError());
        }
        return problem;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e) {
        log.error("Unexpected error", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED);
    }

    /** A platform name in the body that is not in the Platform enum. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ValueInstantiationException v && v.getType().getRawClass() == Platform.class) {
                return invalidPlatform(e);
            }
        }
        return super.handleHttpMessageNotReadable(e, headers, status, request);
    }

    /** A platform name in the path or query that is not in the Platform enum. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException e, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return e.getRequiredType() == Platform.class
                ? invalidPlatform(e) : super.handleTypeMismatch(e, headers, status, request);
    }

    /** Errors Spring raises itself (missing parameter, unknown path and so on). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        log.warn("Request rejected with {}", status.value(), e);
        return super.handleExceptionInternal(e, body, headers, status, request);
    }

    private ResponseEntity<Object> invalidPlatform(Exception e) {
        log.warn("Invalid platform type", e);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Invalid platform type. Supported: " + String.join(", ",
                        Arrays.stream(PlatformType.values()).map(Enum::name).toList()));
        return ResponseEntity.badRequest().body(problem);
    }

    private ProblemDetail problem(HttpStatus status, RuntimeException e) {
        log.warn("Request failed with {}", status.value(), e);
        return ProblemDetail.forStatusAndDetail(status, e.getMessage());
    }
}
