package com.warehouse.inventory.model;

import java.math.BigDecimal;

public record InboundOrderItem(
        Long id,
        Long orderId,
        Long productId,
        String productCode,
        String productName,
        String specification,
        String unit,
        BigDecimal quantity,
        BigDecimal unitCost,
        BigDecimal amount,
        String remark
) {
}
