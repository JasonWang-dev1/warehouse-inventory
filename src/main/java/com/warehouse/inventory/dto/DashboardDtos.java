package com.warehouse.inventory.dto;

import java.math.BigDecimal;
import java.util.List;

public final class DashboardDtos {
    private DashboardDtos() {
    }

    public record DashboardView(
            long activeProducts,
            BigDecimal totalStockQuantity,
            BigDecimal totalStockValue,
            long lowStockProducts,
            long draftInboundOrders,
            long draftOutboundOrders,
            long draftStocktakeOrders,
            List<MovementDtos.View> recentMovements,
            List<AlertDtos.View> openAlerts,
            List<ReportDtos.TrendPoint> trend
    ) {
    }
}
