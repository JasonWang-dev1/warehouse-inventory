package com.warehouse.inventory.model;

import java.time.LocalDateTime;

public record InboundOrder(
        Long id,
        String orderNo,
        String supplier,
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
