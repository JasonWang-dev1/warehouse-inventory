package com.warehouse.inventory.model;

import com.warehouse.inventory.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductTest {

    @Test
    void increaseStockUsesMovingWeightedAverageCost() {
        Product product = Product.create(
                "MAT-001", "钢板", "1.5mm", "张",
                new BigDecimal("10"), new BigDecimal("10"), new BigDecimal("100")
        );

        product.increaseStock(new BigDecimal("10"), new BigDecimal("120"));

        assertEquals(new BigDecimal("20.000"), product.getCurrentStock());
        assertEquals(new BigDecimal("110.0000"), product.getUnitCost());
    }

    @Test
    void increaseStockFromZeroUsesInboundCostDirectly() {
        Product product = Product.create(
                "MAT-002", "螺栓", "M8", "盒",
                new BigDecimal("5"), BigDecimal.ZERO, new BigDecimal("20")
        );

        product.increaseStock(new BigDecimal("3"), new BigDecimal("25.5"));

        assertEquals(new BigDecimal("3.000"), product.getCurrentStock());
        assertEquals(new BigDecimal("25.5000"), product.getUnitCost());
    }

    @Test
    void decreaseStockRejectsInsufficientInventoryWithoutMutation() {
        Product product = Product.create(
                "MAT-003", "纸箱", "五层", "个",
                new BigDecimal("5"), new BigDecimal("4"), new BigDecimal("8")
        );

        BusinessException error = assertThrows(
                BusinessException.class,
                () -> product.decreaseStock(new BigDecimal("5"))
        );

        assertTrue(error.getMessage().contains("库存不足"));
        assertEquals(new BigDecimal("4.000"), product.getCurrentStock());
    }

    @Test
    void reconcileToReturnsSignedDifference() {
        Product product = Product.create(
                "MAT-004", "齿轮油", "20L", "桶",
                new BigDecimal("5"), new BigDecimal("10"), new BigDecimal("200")
        );

        BigDecimal loss = product.reconcileTo(new BigDecimal("8.5"));
        assertEquals(new BigDecimal("-1.500"), loss);
        assertEquals(new BigDecimal("8.500"), product.getCurrentStock());

        BigDecimal gain = product.reconcileTo(new BigDecimal("10"));
        assertEquals(new BigDecimal("1.500"), gain);
        assertEquals(new BigDecimal("10.000"), product.getCurrentStock());
    }

    @Test
    void lowStockAndArchiveRulesFollowInvariants() {
        Product product = Product.create(
                "MAT-005", "变频器", "2.2kW", "台",
                new BigDecimal("8"), new BigDecimal("6"), new BigDecimal("1200")
        );

        assertTrue(product.isLowStock());
        assertThrows(BusinessException.class, product::archive);

        product.increaseStock(new BigDecimal("2"), new BigDecimal("1200"));
        assertFalse(product.isLowStock());
        assertThrows(BusinessException.class, product::archive);

        product.reconcileTo(BigDecimal.ZERO);
        product.archive();
        assertFalse(product.isActive());
        product.activate();
        assertTrue(product.isActive());
    }

    @Test
    void rejectsInvalidInputs() {
        Product product = Product.create(
                "MAT-006", "周转箱", "600×400", "个",
                new BigDecimal("10"), new BigDecimal("3"), new BigDecimal("40")
        );

        assertThrows(BusinessException.class, () -> product.increaseStock(BigDecimal.ZERO, BigDecimal.ONE));
        assertThrows(BusinessException.class, () -> product.increaseStock(BigDecimal.ONE, new BigDecimal("-1")));
        assertThrows(BusinessException.class, () -> product.reconcileTo(new BigDecimal("-1")));
        assertThrows(BusinessException.class, () -> product.changeProfile(
                " ", "名称", "规格", "个", BigDecimal.ZERO
        ));
        assertThrows(BusinessException.class, () -> Product.create(
                "A", "名称", "规格", "个", new BigDecimal("-1"), BigDecimal.ZERO, BigDecimal.ZERO
        ));
    }
}
