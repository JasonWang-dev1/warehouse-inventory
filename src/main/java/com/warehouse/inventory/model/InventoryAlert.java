package com.warehouse.inventory.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InventoryAlert(
        Long id,
        Long productId,
        String productCode,
        String productName,
        String specification,
        String unit,
        BigDecimal currentStock,
        BigDecimal safetyStock,
        BigDecimal shortageQuantity,
        BigDecimal suggestedQuantity,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime resolvedAt
) {
}
