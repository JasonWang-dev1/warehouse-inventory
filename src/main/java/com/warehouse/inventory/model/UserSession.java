package com.warehouse.inventory.model;

import java.time.LocalDateTime;

public record UserSession(
        String tokenHash,
        AppUser user,
        LocalDateTime expiresAt,
        LocalDateTime createdAt
) {
}
