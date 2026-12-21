package com.mart_clone.common.web;

import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Map;

/** The JSON body every service returns for errors. */
public record ErrorResponse(int status, String error, String message, String path, Instant timestamp,
                            Map<String, String> fieldErrors) {

    public static ErrorResponse of(HttpStatus status, String message, String path) {
        return new ErrorResponse(status.value(), status.getReasonPhrase(), message, path, Instant.now(), null);
    }
}
