package com.warehouse.inventory.model;

import com.warehouse.inventory.exception.BusinessException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 商品实体同时维护库存不变量。库存字段没有公开 setter，
 * 所有数量变化必须经过 increaseStock / decreaseStock / reconcileTo。
 */
public class Product {
    private Long id;
    private String code;
    private String name;
    private String specification;
    private String unit;
    private BigDecimal safetyStock;
    private BigDecimal currentStock;
    private BigDecimal unitCost;
    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private Product(Long id, String code, String name, String specification, String unit,
                    BigDecimal safetyStock, BigDecimal currentStock, BigDecimal unitCost,
                    boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.code = requireText(code, "商品编码不能为空");
        this.name = requireText(name, "商品名称不能为空");
        this.specification = requireText(specification, "商品规格不能为空");
        this.unit = requireText(unit, "计量单位不能为空");
        this.safetyStock = nonNegative(safetyStock, "安全库存不能小于 0").setScale(3, RoundingMode.HALF_UP);
        this.currentStock = nonNegative(currentStock, "当前库存不能小于 0").setScale(3, RoundingMode.HALF_UP);
        this.unitCost = nonNegative(unitCost, "单位成本不能小于 0").setScale(4, RoundingMode.HALF_UP);
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Product create(String code, String name, String specification, String unit,
                                 BigDecimal safetyStock, BigDecimal initialStock, BigDecimal unitCost) {
        LocalDateTime now = LocalDateTime.now();
        return new Product(null, code, name, specification, unit, safetyStock, initialStock, unitCost,
                true, now, now);
    }

    public static Product restore(Long id, String code, String name, String specification, String unit,
                                  BigDecimal safetyStock, BigDecimal currentStock, BigDecimal unitCost,
                                  boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) {
        return new Product(id, code, name, specification, unit, safetyStock, currentStock, unitCost,
                active, createdAt, updatedAt);
    }

    public void changeProfile(String code, String name, String specification, String unit,
                              BigDecimal safetyStock) {
        this.code = requireText(code, "商品编码不能为空");
        this.name = requireText(name, "商品名称不能为空");
        this.specification = requireText(specification, "商品规格不能为空");
        this.unit = requireText(unit, "计量单位不能为空");
        this.safetyStock = nonNegative(safetyStock, "安全库存不能小于 0").setScale(3, RoundingMode.HALF_UP);
    }

    /**
     * 入库会增加库存，并以移动加权平均法更新单位成本。
     */
    public void increaseStock(BigDecimal quantity, BigDecimal inboundUnitCost) {
        BigDecimal qty = positive(quantity, "入库数量必须大于 0").setScale(3, RoundingMode.HALF_UP);
        if (qty.signum() <= 0) {
            throw new BusinessException("入库数量必须大于 0");
        }
        BigDecimal cost = nonNegative(inboundUnitCost, "入库单价不能小于 0").setScale(4, RoundingMode.HALF_UP);
        BigDecimal oldStock = currentStock;
        BigDecimal newStock = oldStock.add(qty);
        BigDecimal oldValue = oldStock.multiply(unitCost);
        BigDecimal inboundValue = qty.multiply(cost);
        this.unitCost = oldValue.add(inboundValue).divide(newStock, 4, RoundingMode.HALF_UP);
        this.currentStock = newStock;
    }

    public void decreaseStock(BigDecimal quantity) {
        BigDecimal qty = positive(quantity, "出库数量必须大于 0").setScale(3, RoundingMode.HALF_UP);
        if (qty.signum() <= 0) {
            throw new BusinessException("出库数量必须大于 0");
        }
        ensureCanDecrease(qty);
        this.currentStock = currentStock.subtract(qty);
    }

    public void ensureCanDecrease(BigDecimal quantity) {
        BigDecimal qty = positive(quantity, "出库数量必须大于 0").setScale(3, RoundingMode.HALF_UP);
        if (qty.signum() <= 0) {
            throw new BusinessException("出库数量必须大于 0");
        }
        if (currentStock.compareTo(qty) < 0) {
            throw new BusinessException(
                    "商品【" + name + "】库存不足：当前 " + plain(currentStock)
                            + " " + unit + "，需要 " + plain(qty) + " " + unit);
        }
    }

    /**
     * 将账面库存校准到实盘数量，返回带符号的差异。
     */
    public BigDecimal reconcileTo(BigDecimal actualQuantity) {
        BigDecimal actual = nonNegative(actualQuantity, "实盘数量不能小于 0").setScale(3, RoundingMode.HALF_UP);
        BigDecimal difference = actual.subtract(currentStock);
        this.currentStock = actual;
        return difference;
    }

    public boolean isLowStock() {
        return safetyStock.signum() > 0 && currentStock.compareTo(safetyStock) < 0;
    }

    public void archive() {
        if (currentStock.signum() > 0) {
            throw new BusinessException("当前库存不为 0，不能删除商品档案");
        }
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public void assignId(Long id) {
        if (this.id == null) {
            this.id = id;
        }
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(message);
        }
        return value.trim();
    }

    private static BigDecimal nonNegative(BigDecimal value, String message) {
        if (value == null || value.signum() < 0) {
            throw new BusinessException(message);
        }
        return value;
    }

    private static BigDecimal positive(BigDecimal value, String message) {
        if (value == null || value.signum() <= 0) {
            throw new BusinessException(message);
        }
        return value;
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getSpecification() {
        return specification;
    }

    public String getUnit() {
        return unit;
    }

    public BigDecimal getSafetyStock() {
        return safetyStock;
    }

    public BigDecimal getCurrentStock() {
        return currentStock;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public boolean isActive() {
        return active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
