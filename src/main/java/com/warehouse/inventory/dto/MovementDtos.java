package com.warehouse.inventory.dto;

import com.warehouse.inventory.model.MovementType;
import com.warehouse.inventory.model.StockMovement;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class MovementDtos {
    private MovementDtos() {
    }

    public record View(
            Long id,
            Long productId,
            String productCode,
            String productName,
            String unit,
            MovementType businessType,
            String businessTypeLabel,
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
        public static View from(StockMovement movement) {
            return new View(
                    movement.id(), movement.productId(), movement.productCode(), movement.productName(),
                    movement.unit(), movement.businessType(), movement.businessType().getLabel(),
                    movement.direction(), movement.quantity(), movement.beforeStock(), movement.afterStock(),
                    movement.unitCost(), movement.amount(), movement.referenceType(), movement.referenceNo(),
                    movement.occurredAt(), movement.remark()
            );
        }
    }
}
