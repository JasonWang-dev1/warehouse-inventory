package com.warehouse.inventory.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record StocktakeOrder(
        Long id,
        String orderNo,
        LocalDate countDate,
        DocumentStatus status,
        String remark,
        String createdBy,
        LocalDateTime createdAt,
        String auditedBy,
        LocalDateTime auditedAt,
        String cancelledBy,
        LocalDateTime cancelledAt,
        String cancelReason
) {
}
