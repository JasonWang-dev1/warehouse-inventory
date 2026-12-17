package com.warehouse.inventory.dto;

import com.warehouse.inventory.model.InventoryAlert;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class AlertDtos {
    private AlertDtos() {
    }

    public record View(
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
        public static View from(InventoryAlert alert) {
            return new View(alert.id(), alert.productId(), alert.productCode(), alert.productName(),
                    alert.specification(), alert.unit(), alert.currentStock(), alert.safetyStock(),
                    alert.shortageQuantity(), alert.suggestedQuantity(), alert.status(), alert.createdAt(),
                    alert.updatedAt(), alert.resolvedAt());
        }
    }
}
