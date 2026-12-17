package com.warehouse.inventory.model;

import java.time.LocalDateTime;

public record OutboundOrder(
        Long id,
        String orderNo,
        String recipient,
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
