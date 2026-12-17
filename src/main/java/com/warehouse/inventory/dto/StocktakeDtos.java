package com.warehouse.inventory.dto;

import com.warehouse.inventory.model.StocktakeItem;
import com.warehouse.inventory.model.StocktakeOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class StocktakeDtos {
    private StocktakeDtos() {
    }

    public record ItemRequest(
            @NotNull(message = "请选择盘点商品")
            Long productId,
            @NotNull(message = "实盘数量不能为空")
            @DecimalMin(value = "0", message = "实盘数量不能小于 0")
            @Digits(integer = 15, fraction = 3, message = "实盘数量最多保留 3 位小数")
            BigDecimal actualQuantity
    ) {
    }

    public record CreateRequest(
            @NotNull(message = "盘点日期不能为空")
            LocalDate countDate,
            @Size(max = 500, message = "备注不能超过 500 个字符")
            String remark,
            @NotBlank(message = "盘点人不能为空")
            @Size(max = 50, message = "盘点人不能超过 50 个字符")
            String createdBy,
            @NotEmpty(message = "盘点单至少需要一条商品明细")
            @Valid
            List<ItemRequest> items
    ) {
    }

    public record ItemView(
            Long id,
            Long productId,
            String productCode,
            String productName,
            String specification,
            String unit,
            BigDecimal bookQuantity,
            BigDecimal actualQuantity,
            BigDecimal differenceQuantity
    ) {
        public static ItemView from(StocktakeItem item) {
            return new ItemView(item.id(), item.productId(), item.productCode(), item.productName(),
                    item.specification(), item.unit(), item.bookQuantity(), item.actualQuantity(),
                    item.differenceQuantity());
        }
    }

    public record OrderView(
            StocktakeOrder order,
            List<ItemView> items,
            long gainCount,
            long lossCount
    ) {
        public static OrderView of(StocktakeOrder order, List<StocktakeItem> items) {
            long gains = items.stream().filter(item -> item.differenceQuantity().signum() > 0).count();
            long losses = items.stream().filter(item -> item.differenceQuantity().signum() < 0).count();
            return new OrderView(order, items.stream().map(ItemView::from).toList(), gains, losses);
        }
    }
}
