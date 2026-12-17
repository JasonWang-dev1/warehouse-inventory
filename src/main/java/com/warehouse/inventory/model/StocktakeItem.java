package com.warehouse.inventory.model;

import java.math.BigDecimal;

public record StocktakeItem(
        Long id,
        Long stocktakeId,
        Long productId,
        String productCode,
        String productName,
        String specification,
        String unit,
        BigDecimal bookQuantity,
        BigDecimal actualQuantity,
        BigDecimal differenceQuantity
) {
}
