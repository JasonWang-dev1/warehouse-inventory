package com.warehouse.inventory.model;

import java.math.BigDecimal;

public record OutboundOrderItem(
        Long id,
        Long orderId,
        Long productId,
        String productCode,
        String productName,
        String specification,
        String unit,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal amount,
        String remark
) {
}
