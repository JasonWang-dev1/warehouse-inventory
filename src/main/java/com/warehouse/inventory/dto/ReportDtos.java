package com.warehouse.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ReportDtos {
    private ReportDtos() {
    }

    public record Row(
            Long productId,
            String productCode,
            String productName,
            String specification,
            String unit,
            BigDecimal unitCost,
            BigDecimal openingQuantity,
            BigDecimal inboundQuantity,
            BigDecimal outboundQuantity,
            BigDecimal closingQuantity,
            BigDecimal closingAmount
    ) {
    }

    public record MonthlyReport(
            String month,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime generatedAt,
            List<Row> rows,
            BigDecimal totalOpeningQuantity,
            BigDecimal totalInboundQuantity,
            BigDecimal totalOutboundQuantity,
            BigDecimal totalClosingQuantity,
            BigDecimal totalClosingAmount
    ) {
    }

    public record TrendPoint(
            String month,
            BigDecimal inboundQuantity,
            BigDecimal outboundQuantity,
            BigDecimal closingAmount
    ) {
    }
}
