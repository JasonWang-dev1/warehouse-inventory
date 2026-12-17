package com.warehouse.inventory.common;

import jakarta.servlet.http.HttpServletRequest;

public final class AuthTokenUtils {
    private AuthTokenUtils() {
    }

    public static String resolve(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = authorization.substring(7).trim();
            return token.isEmpty() ? null : token;
        }
        String token = request.getHeader("X-Session-Token");
        return token == null || token.isBlank() ? null : token.trim();
    }
}
