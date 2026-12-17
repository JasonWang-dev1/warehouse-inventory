package com.warehouse.inventory.model;

import java.time.LocalDateTime;

public record AppUser(
        Long id,
        String username,
        String passwordHash,
        String passwordSalt,
        String displayName,
        String role,
        LocalDateTime createdAt
) {
}
