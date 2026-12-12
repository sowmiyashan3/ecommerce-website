package com.mart_clone.common.client;

import com.mart_clone.common.web.ApiException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Checks the shared key on endpoints that only other services may call. */
public final class InternalAuth {

    public static final String HEADER = "X-Internal-Api-Key";

    private InternalAuth() {
    }

    public static void require(String providedKey, ServicesProperties properties) {
        String expected = properties.getInternalApiKey();
        if (expected == null || expected.isBlank() || providedKey == null
            || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), providedKey.getBytes(StandardCharsets.UTF_8))) {
            throw ApiException.forbidden("Internal endpoint");
        }
    }
}
