package com.warehouse.inventory.model;

import java.math.BigDecimal;

public record MonthlyInventoryRow(
        Long productId,
        String productCode,
        String productName,
        String specification,
        String unit,
        BigDecimal unitCost,
        BigDecimal openingQuantity,
        BigDecimal inboundQuantity,
        BigDecimal outboundQuantity
) {
}
