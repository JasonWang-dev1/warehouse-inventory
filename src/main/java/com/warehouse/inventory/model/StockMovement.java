package com.warehouse.inventory.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StockMovement(
        Long id,
        Long productId,
        String productCode,
        String productName,
        String unit,
        MovementType businessType,
        MovementType.Direction direction,
        BigDecimal quantity,
        BigDecimal beforeStock,
        BigDecimal afterStock,
        BigDecimal unitCost,
        BigDecimal amount,
        String referenceType,
        String referenceNo,
        LocalDateTime occurredAt,
        String remark
) {
}
