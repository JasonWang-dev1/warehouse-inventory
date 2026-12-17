package com.warehouse.inventory.service;

import com.warehouse.inventory.common.ValueUtils;
import com.warehouse.inventory.dto.AlertDtos;
import com.warehouse.inventory.dto.DashboardDtos;
import com.warehouse.inventory.dto.MovementDtos;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.model.Product;
import com.warehouse.inventory.repository.InboundOrderRepository;
import com.warehouse.inventory.repository.OutboundOrderRepository;
import com.warehouse.inventory.repository.ProductRepository;
import com.warehouse.inventory.repository.StockMovementRepository;
import com.warehouse.inventory.repository.StocktakeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 仪表盘聚合服务。
 * 一次性汇总库存规模、低库存、待审核单据、最近流水与近 6 个月趋势。
 */
@Service
public class DashboardService {
    private final ProductRepository productRepository;
    private final InboundOrderRepository inboundOrderRepository;
    private final OutboundOrderRepository outboundOrderRepository;
    private final StocktakeRepository stocktakeRepository;
    private final StockMovementRepository movementRepository;
    private final AlertService alertService;
    private final ReportService reportService;

    public DashboardService(ProductRepository productRepository,
                            InboundOrderRepository inboundOrderRepository,
                            OutboundOrderRepository outboundOrderRepository,
                            StocktakeRepository stocktakeRepository,
                            StockMovementRepository movementRepository,
                            AlertService alertService,
                            ReportService reportService) {
        this.productRepository = productRepository;
        this.inboundOrderRepository = inboundOrderRepository;
        this.outboundOrderRepository = outboundOrderRepository;
        this.stocktakeRepository = stocktakeRepository;
        this.movementRepository = movementRepository;
        this.alertService = alertService;
        this.reportService = reportService;
    }

    @Transactional(readOnly = true)
    public DashboardDtos.DashboardView load() {
        List<Product> products = productRepository.findActive();
        BigDecimal totalQuantity = BigDecimal.ZERO;
        BigDecimal totalValue = BigDecimal.ZERO;
        long lowStock = 0;
        for (Product product : products) {
            // 仪表盘库存金额使用“当前库存 × 当前移动平均成本”，与月报期末金额口径一致。
            totalQuantity = totalQuantity.add(product.getCurrentStock());
            totalValue = totalValue.add(product.getCurrentStock().multiply(product.getUnitCost()));
            if (product.isLowStock()) {
                lowStock++;
            }
        }
        List<AlertDtos.View> alerts = alertService.list(true).stream()
                // 仪表盘只展示缺口最大的前 5 条预警，完整列表在预警页面查看。
                .limit(5)
                .map(AlertDtos.View::from)
                .toList();
        List<MovementDtos.View> recent = movementRepository.findRecent(7).stream()
                .map(MovementDtos.View::from)
                .toList();

        return new DashboardDtos.DashboardView(
                products.size(), ValueUtils.quantity(totalQuantity), ValueUtils.money(totalValue), lowStock,
                inboundOrderRepository.countByStatus(DocumentStatus.DRAFT),
                outboundOrderRepository.countByStatus(DocumentStatus.DRAFT),
                stocktakeRepository.countByStatus(DocumentStatus.DRAFT),
                recent, alerts, reportService.trend(6)
        );
    }
}
