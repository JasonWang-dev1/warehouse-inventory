package com.warehouse.inventory.dto;

import com.warehouse.inventory.model.InboundOrder;
import com.warehouse.inventory.model.InboundOrderItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class InboundDtos {
    private InboundDtos() {
    }

    public record LineRequest(
            @NotNull(message = "请选择入库商品")
            Long productId,
            @NotNull(message = "入库数量不能为空")
            @DecimalMin(value = "0.001", message = "入库数量必须大于 0")
            @Digits(integer = 15, fraction = 3, message = "入库数量最多保留 3 位小数")
            BigDecimal quantity,
            @NotNull(message = "入库单价不能为空")
            @DecimalMin(value = "0", message = "入库单价不能小于 0")
            @Digits(integer = 14, fraction = 4, message = "入库单价最多保留 4 位小数")
            BigDecimal unitCost,
            @Size(max = 300, message = "明细备注不能超过 300 个字符")
            String remark
    ) {
    }

    public record CreateRequest(
            @NotBlank(message = "供应商不能为空")
            @Size(max = 100, message = "供应商不能超过 100 个字符")
            String supplier,
            @Size(max = 500, message = "备注不能超过 500 个字符")
            String remark,
            @NotBlank(message = "制单人不能为空")
            @Size(max = 50, message = "制单人不能超过 50 个字符")
            String createdBy,
            @NotEmpty(message = "入库单至少需要一条商品明细")
            @Valid
            List<LineRequest> items
    ) {
    }

    public record ItemView(
            Long id,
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
        public static ItemView from(InboundOrderItem item) {
            return new ItemView(item.id(), item.productId(), item.productCode(), item.productName(),
                    item.specification(), item.unit(), item.quantity(), item.unitCost(), item.amount(),
                    item.remark());
        }
    }

    public record OrderView(
            InboundOrder order,
            List<ItemView> items,
            BigDecimal totalQuantity,
            BigDecimal totalAmount
    ) {
        public static OrderView of(InboundOrder order, List<InboundOrderItem> items) {
            BigDecimal quantity = items.stream().map(InboundOrderItem::quantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal amount = items.stream().map(InboundOrderItem::amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new OrderView(order, items.stream().map(ItemView::from).toList(), quantity, amount);
        }
    }
}
