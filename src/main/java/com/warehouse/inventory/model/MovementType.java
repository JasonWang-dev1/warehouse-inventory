package com.warehouse.inventory.model;

public enum MovementType {
    INITIAL("期初建账", Direction.IN),
    INBOUND("采购入库", Direction.IN),
    OUTBOUND("销售出库", Direction.OUT),
    INBOUND_REVERSAL("入库撤销", Direction.OUT),
    OUTBOUND_REVERSAL("出库撤销", Direction.IN),
    STOCKTAKE_GAIN("盘盈调整", Direction.IN),
    STOCKTAKE_LOSS("盘亏调整", Direction.OUT);

    private final String label;
    private final Direction direction;

    MovementType(String label, Direction direction) {
        this.label = label;
        this.direction = direction;
    }

    public String getLabel() {
        return label;
    }

    public Direction getDirection() {
        return direction;
    }

    public enum Direction {
        IN,
        OUT
    }
}
