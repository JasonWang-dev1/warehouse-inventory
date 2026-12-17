package com.warehouse.inventory.dto;

import com.warehouse.inventory.common.ValueUtils;
import com.warehouse.inventory.model.Product;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class ProductDtos {
    private ProductDtos() {
    }

    public record CreateRequest(
            @NotBlank(message = "商品编码不能为空")
            @Size(max = 50, message = "商品编码不能超过 50 个字符")
            String code,
            @NotBlank(message = "商品名称不能为空")
            @Size(max = 100, message = "商品名称不能超过 100 个字符")
            String name,
            @NotBlank(message = "商品规格不能为空")
            @Size(max = 150, message = "商品规格不能超过 150 个字符")
            String specification,
            @NotBlank(message = "计量单位不能为空")
            @Size(max = 20, message = "计量单位不能超过 20 个字符")
            String unit,
            @NotNull(message = "安全库存不能为空")
            @DecimalMin(value = "0", message = "安全库存不能小于 0")
            @Digits(integer = 15, fraction = 3, message = "安全库存最多保留 3 位小数")
            BigDecimal safetyStock,
            @NotNull(message = "期初库存不能为空")
            @DecimalMin(value = "0", message = "期初库存不能小于 0")
            @Digits(integer = 15, fraction = 3, message = "期初库存最多保留 3 位小数")
            BigDecimal initialStock,
            @NotNull(message = "单位成本不能为空")
            @DecimalMin(value = "0", message = "单位成本不能小于 0")
            @Digits(integer = 14, fraction = 4, message = "单位成本最多保留 4 位小数")
            BigDecimal unitCost
    ) {
    }

    public record UpdateRequest(
            @NotBlank(message = "商品编码不能为空")
            @Size(max = 50, message = "商品编码不能超过 50 个字符")
            String code,
            @NotBlank(message = "商品名称不能为空")
            @Size(max = 100, message = "商品名称不能超过 100 个字符")
            String name,
            @NotBlank(message = "商品规格不能为空")
            @Size(max = 150, message = "商品规格不能超过 150 个字符")
            String specification,
            @NotBlank(message = "计量单位不能为空")
            @Size(max = 20, message = "计量单位不能超过 20 个字符")
            String unit,
            @NotNull(message = "安全库存不能为空")
            @DecimalMin(value = "0", message = "安全库存不能小于 0")
            @Digits(integer = 15, fraction = 3, message = "安全库存最多保留 3 位小数")
            BigDecimal safetyStock
    ) {
    }

    public record Response(
            Long id,
            String code,
            String name,
            String specification,
            String unit,
            BigDecimal safetyStock,
            BigDecimal currentStock,
            BigDecimal unitCost,
            BigDecimal stockValue,
            boolean active,
            boolean lowStock,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static Response from(Product product) {
            BigDecimal value = ValueUtils.money(product.getCurrentStock().multiply(product.getUnitCost()));
            return new Response(
                    product.getId(), product.getCode(), product.getName(), product.getSpecification(),
                    product.getUnit(), product.getSafetyStock(), product.getCurrentStock(),
                    product.getUnitCost(), value, product.isActive(), product.isLowStock(),
                    product.getCreatedAt(), product.getUpdatedAt()
            );
        }
    }
}
