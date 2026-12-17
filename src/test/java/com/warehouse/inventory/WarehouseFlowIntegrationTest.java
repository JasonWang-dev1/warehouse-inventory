package com.warehouse.inventory;

import com.warehouse.inventory.common.PageResult;
import com.warehouse.inventory.dto.AlertDtos;
import com.warehouse.inventory.dto.DashboardDtos;
import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.InboundDtos;
import com.warehouse.inventory.dto.MovementDtos;
import com.warehouse.inventory.dto.OutboundDtos;
import com.warehouse.inventory.dto.ProductDtos;
import com.warehouse.inventory.dto.ReportDtos;
import com.warehouse.inventory.dto.StocktakeDtos;
import com.warehouse.inventory.exception.BusinessException;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.model.MovementType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WarehouseFlowIntegrationTest extends IntegrationTestSupport {

    @Test
    void productCodeIsUniqueAndArchiveOnlyWhenStockIsZero() {
        ProductDtos.Response product = createProduct("mat-900", "0", "5", "3.00");
        assertEquals("MAT-900", product.code());
        assertEquals(new BigDecimal("0.00"), product.stockValue());

        BusinessException duplicate = assertThrows(
                BusinessException.class,
                () -> createProduct("MAT-900", "1", "5", "3.00")
        );
        assertTrue(duplicate.getMessage().contains("已存在"));

        ProductDtos.Response updated = productService.update(product.id(), new ProductDtos.UpdateRequest(
                "mat-901", "更新后的商品", "新规格", "箱", new BigDecimal("12")
        ));
        assertEquals("MAT-901", updated.code());
        assertEquals(new BigDecimal("12.000"), updated.safetyStock());
        assertTrue(updated.lowStock());

        ProductDtos.Response withStock = createProduct("MAT-902", "2", "1", "5.00");
        assertThrows(BusinessException.class, () -> productService.archive(withStock.id()));

        productService.archive(product.id());
        assertFalse(productService.get(product.id()).active());
        assertThrows(BusinessException.class, () -> createProduct("MAT-901", "0", "1", "1.00"));

        ProductDtos.Response restored = productService.restore(product.id());
        assertTrue(restored.active());
    }

    @Test
    void inboundApprovalPostsStockAndMovementAndCancellationReversesIt() {
        ProductDtos.Response product = createProduct("MAT-101", "10", "5", "100.00");
        InboundDtos.OrderView draft = inboundService.create(new InboundDtos.CreateRequest(
                "华东钢材", "采购入库", "制单员",
                List.of(new InboundDtos.LineRequest(
                        product.id(), new BigDecimal("10"), new BigDecimal("120.00"), "批次 A"
                ))
        ));
        assertEquals(DocumentStatus.DRAFT, draft.order().status());
        assertEquals(new BigDecimal("1200.00"), draft.totalAmount());

        InboundDtos.OrderView approved = inboundService.approve(
                draft.order().id(), new DocumentRequests.ActionRequest("审核员")
        );
        assertEquals(DocumentStatus.APPROVED, approved.order().status());
        assertNotNull(approved.order().auditedAt());

        ProductDtos.Response afterInbound = productService.get(product.id());
        assertEquals(new BigDecimal("20.000"), afterInbound.currentStock());
        assertEquals(new BigDecimal("110.0000"), afterInbound.unitCost());

        PageResult<MovementDtos.View> inboundMovements = inventoryQueryService.searchMovements(
                product.id(), MovementType.INBOUND, null, null, 1, 10
        );
        assertEquals(1, inboundMovements.total());
        assertEquals(new BigDecimal("10.000"), inboundMovements.items().get(0).beforeStock());
        assertEquals(new BigDecimal("20.000"), inboundMovements.items().get(0).afterStock());

        InboundDtos.OrderView cancelled = inboundService.cancel(
                draft.order().id(),
                new DocumentRequests.CancelRequest("仓管员", "供应商取消供货")
        );
        assertEquals(DocumentStatus.CANCELLED, cancelled.order().status());
        assertEquals(new BigDecimal("10.000"), productService.get(product.id()).currentStock());
        assertEquals(1, inventoryQueryService.searchMovements(
                product.id(), MovementType.INBOUND_REVERSAL, null, null, 1, 10
        ).total());

        assertThrows(BusinessException.class, () -> inboundService.cancel(
                draft.order().id(), new DocumentRequests.CancelRequest("仓管员", null)
        ));

        InboundDtos.OrderView draftToCancel = inboundService.create(new InboundDtos.CreateRequest(
                "临时供应商", null, "制单员",
                List.of(new InboundDtos.LineRequest(
                        product.id(), BigDecimal.ONE, new BigDecimal("100"), null
                ))
        ));
        inboundService.cancel(
                draftToCancel.order().id(), new DocumentRequests.CancelRequest("制单员", "登记错误")
        );
        assertEquals(new BigDecimal("10.000"), productService.get(product.id()).currentStock());
    }

    @Test
    void outboundApprovalRollsBackWholeOrderWhenOneLineHasInsufficientStock() {
        ProductDtos.Response first = createProduct("MAT-201", "5", "1", "10.00");
        ProductDtos.Response second = createProduct("MAT-202", "5", "1", "20.00");

        OutboundDtos.OrderView orderToFail = outboundService.create(new OutboundDtos.CreateRequest(
                "装配车间", "整单回滚测试", "制单员",
                List.of(
                        new OutboundDtos.LineRequest(first.id(), new BigDecimal("2"), new BigDecimal("15"), null),
                        new OutboundDtos.LineRequest(second.id(), new BigDecimal("4"), new BigDecimal("30"), null)
                )
        ));
        OutboundDtos.OrderView consumeSecond = createOutbound(second.id(), "3", "30");
        outboundService.approve(consumeSecond.order().id(), new DocumentRequests.ActionRequest("审核员"));

        BusinessException error = assertThrows(
                BusinessException.class,
                () -> outboundService.approve(
                        orderToFail.order().id(), new DocumentRequests.ActionRequest("审核员")
                )
        );
        assertTrue(error.getMessage().contains("库存不足"));

        assertEquals(new BigDecimal("5.000"), productService.get(first.id()).currentStock());
        assertEquals(new BigDecimal("2.000"), productService.get(second.id()).currentStock());
        assertEquals(DocumentStatus.DRAFT, outboundService.get(orderToFail.order().id()).order().status());
        Integer failedOrderMovements = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stock_movements WHERE reference_no = ?",
                Integer.class, orderToFail.order().orderNo()
        );
        assertEquals(0, failedOrderMovements);
    }

    @Test
    void concurrentOutboundApprovalHonorsRowLockAndStockCheck() throws Exception {
        ProductDtos.Response product = createProduct("MAT-203", "10", "1", "10.00");
        OutboundDtos.OrderView orderA = createOutbound(product.id(), "8", "20");
        OutboundDtos.OrderView orderB = createOutbound(product.id(), "8", "20");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Boolean> taskA = approvalTask(orderA.order().id(), ready, start);
            Callable<Boolean> taskB = approvalTask(orderB.order().id(), ready, start);
            Future<Boolean> resultA = executor.submit(taskA);
            Future<Boolean> resultB = executor.submit(taskB);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            int successes = (resultA.get(10, TimeUnit.SECONDS) ? 1 : 0)
                    + (resultB.get(10, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successes);
        } finally {
            executor.shutdownNow();
        }

        assertEquals(new BigDecimal("2.000"), productService.get(product.id()).currentStock());
        long approved = outboundService.list(null, null).stream()
                .filter(order -> order.order().status() == DocumentStatus.APPROVED)
                .count();
        long drafts = outboundService.list(null, null).stream()
                .filter(order -> order.order().status() == DocumentStatus.DRAFT)
                .count();
        assertEquals(1, approved);
        assertEquals(1, drafts);
        assertEquals(1, inventoryQueryService.searchMovements(
                product.id(), MovementType.OUTBOUND, null, null, 1, 10
        ).total());
    }

    @Test
    void approvedOutboundCancellationReplenishesStockAndRefreshesAlerts() {
        ProductDtos.Response product = createProduct("MAT-204", "10", "8", "10.00");
        OutboundDtos.OrderView outbound = createOutbound(product.id(), "4", "18");
        outboundService.approve(outbound.order().id(), new DocumentRequests.ActionRequest("审核员"));
        assertEquals(new BigDecimal("6.000"), productService.get(product.id()).currentStock());

        List<AlertDtos.View> openAlerts = inventoryQueryService.listAlerts(true);
        assertEquals(1, openAlerts.size());
        assertEquals(new BigDecimal("2.000"), openAlerts.get(0).shortageQuantity());
        assertEquals(new BigDecimal("10.000"), openAlerts.get(0).suggestedQuantity());

        OutboundDtos.OrderView cancelled = outboundService.cancel(
                outbound.order().id(), new DocumentRequests.CancelRequest("仓管员", "发错车间")
        );
        assertEquals(DocumentStatus.CANCELLED, cancelled.order().status());
        assertEquals(new BigDecimal("10.000"), productService.get(product.id()).currentStock());
        assertTrue(inventoryQueryService.listAlerts(true).isEmpty());
        assertEquals("RESOLVED", inventoryQueryService.listAlerts(false).get(0).status());
        assertEquals(1, inventoryQueryService.searchMovements(
                product.id(), MovementType.OUTBOUND_REVERSAL, null, null, 1, 10
        ).total());

        OutboundDtos.OrderView draft = createOutbound(product.id(), "1", "18");
        outboundService.cancel(draft.order().id(), new DocumentRequests.CancelRequest("仓管员", null));
        assertEquals(new BigDecimal("10.000"), productService.get(product.id()).currentStock());
        assertThrows(BusinessException.class, () -> outboundService.approve(
                draft.order().id(), new DocumentRequests.ActionRequest("审核员")
        ));
    }

    @Test
    void stocktakeComputesDifferencesAndApprovalAdjustsStockWithGainAndLossMovements() {
        ProductDtos.Response gainProduct = createProduct("MAT-301", "10", "2", "12.00");
        ProductDtos.Response lossProduct = createProduct("MAT-302", "10", "2", "15.00");
        StocktakeDtos.OrderView draft = stocktakeService.create(new StocktakeDtos.CreateRequest(
                LocalDate.now(), "月末盘点", "盘点员",
                List.of(
                        new StocktakeDtos.ItemRequest(gainProduct.id(), new BigDecimal("12")),
                        new StocktakeDtos.ItemRequest(lossProduct.id(), new BigDecimal("8.5"))
                )
        ));
        assertEquals(1, draft.gainCount());
        assertEquals(1, draft.lossCount());
        assertEquals(new BigDecimal("2.000"), draft.items().get(0).differenceQuantity());
        assertEquals(new BigDecimal("-1.500"), draft.items().get(1).differenceQuantity());

        StocktakeDtos.OrderView approved = stocktakeService.approve(
                draft.order().id(), new DocumentRequests.ActionRequest("仓库主管")
        );
        assertEquals(DocumentStatus.APPROVED, approved.order().status());
        assertEquals(new BigDecimal("12.000"), productService.get(gainProduct.id()).currentStock());
        assertEquals(new BigDecimal("8.500"), productService.get(lossProduct.id()).currentStock());
        assertEquals(1, inventoryQueryService.searchMovements(
                gainProduct.id(), MovementType.STOCKTAKE_GAIN, null, null, 1, 10
        ).total());
        assertEquals(1, inventoryQueryService.searchMovements(
                lossProduct.id(), MovementType.STOCKTAKE_LOSS, null, null, 1, 10
        ).total());

        assertThrows(BusinessException.class, () -> stocktakeService.cancel(
                draft.order().id(), new DocumentRequests.CancelRequest("盘点员", null)
        ));
        assertThrows(BusinessException.class, () -> stocktakeService.approve(
                draft.order().id(), new DocumentRequests.ActionRequest("仓库主管")
        ));

        StocktakeDtos.OrderView anotherDraft = stocktakeService.create(new StocktakeDtos.CreateRequest(
                LocalDate.now(), "抽盘", "盘点员",
                List.of(new StocktakeDtos.ItemRequest(gainProduct.id(), new BigDecimal("12")))
        ));
        StocktakeDtos.OrderView cancelled = stocktakeService.cancel(
                anotherDraft.order().id(), new DocumentRequests.CancelRequest("盘点员", "取消抽盘")
        );
        assertEquals(DocumentStatus.CANCELLED, cancelled.order().status());
    }

    @Test
    void alertLifecycleCreatesReplenishmentSuggestionAndResolvesThenReopens() {
        ProductDtos.Response product = createProduct("MAT-401", "5", "10", "20.00");
        List<AlertDtos.View> initialAlerts = inventoryQueryService.listAlerts(true);
        assertEquals(1, initialAlerts.size());
        assertEquals(new BigDecimal("5.000"), initialAlerts.get(0).shortageQuantity());
        assertEquals(new BigDecimal("15.000"), initialAlerts.get(0).suggestedQuantity());
        assertEquals(1, alertService.refreshAll());

        approveInbound(product.id(), "10", "20");
        assertTrue(inventoryQueryService.listAlerts(true).isEmpty());
        List<AlertDtos.View> resolved = inventoryQueryService.listAlerts(false);
        assertEquals(1, resolved.size());
        assertEquals("RESOLVED", resolved.get(0).status());
        assertNotNull(resolved.get(0).resolvedAt());

        OutboundDtos.OrderView outbound = createOutbound(product.id(), "8", "25");
        outboundService.approve(outbound.order().id(), new DocumentRequests.ActionRequest("审核员"));
        List<AlertDtos.View> reopened = inventoryQueryService.listAlerts(true);
        assertEquals(1, reopened.size());
        assertEquals(new BigDecimal("3.000"), reopened.get(0).shortageQuantity());
        assertEquals(new BigDecimal("13.000"), reopened.get(0).suggestedQuantity());
        assertEquals("OPEN", reopened.get(0).status());
    }

    @Test
    void movementQuerySupportsProductTypeDateAndPaginationFilters() {
        ProductDtos.Response product = createProduct("MAT-501", "10", "2", "10.00");
        approveInbound(product.id(), "5", "10");
        OutboundDtos.OrderView outbound = createOutbound(product.id(), "3", "15");
        outboundService.approve(outbound.order().id(), new DocumentRequests.ActionRequest("审核员"));

        PageResult<MovementDtos.View> page = inventoryQueryService.searchMovements(
                product.id(), null, LocalDate.now(), LocalDate.now(), 1, 2
        );
        assertEquals(3, page.total());
        assertEquals(2, page.items().size());
        assertEquals(2, page.totalPages());

        PageResult<MovementDtos.View> filtered = inventoryQueryService.searchMovements(
                product.id(), MovementType.OUTBOUND, null, null, 1, 10
        );
        assertEquals(1, filtered.total());
        assertEquals("OUT", filtered.items().get(0).direction().name());

        PageResult<MovementDtos.View> future = inventoryQueryService.searchMovements(
                product.id(), null, LocalDate.now().plusDays(1), null, 1, 10
        );
        assertEquals(0, future.total());
        assertThrows(BusinessException.class, () -> inventoryQueryService.searchMovements(
                null, null, LocalDate.now().plusDays(1), LocalDate.now(), 1, 10
        ));
        assertThrows(BusinessException.class, () -> inventoryQueryService.searchMovements(
                null, null, null, null, 0, 10
        ));
        assertThrows(BusinessException.class, () -> inventoryQueryService.searchMovements(
                null, null, null, null, 1, 101
        ));
    }

    @Test
    void monthlyReportCalculatesOpeningInboundOutboundClosingAndAmount() {
        ProductDtos.Response product = createProduct("MAT-601", "5", "1", "10.00");
        approveInbound(product.id(), "10", "10");
        OutboundDtos.OrderView outbound = createOutbound(product.id(), "4", "15");
        outboundService.approve(outbound.order().id(), new DocumentRequests.ActionRequest("审核员"));

        YearMonth current = YearMonth.now();
        LocalDateTime previousMonth = current.minusMonths(1).atDay(15).atTime(12, 0);
        jdbcTemplate.update(
                "UPDATE stock_movements SET occurred_at = ? WHERE business_type = 'INITIAL'",
                Timestamp.valueOf(previousMonth)
        );

        ReportDtos.MonthlyReport report = reportService.monthly(current.toString());
        ReportDtos.Row row = report.rows().stream()
                .filter(item -> item.productId().equals(product.id()))
                .findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("5.000"), row.openingQuantity());
        assertEquals(new BigDecimal("10.000"), row.inboundQuantity());
        assertEquals(new BigDecimal("4.000"), row.outboundQuantity());
        assertEquals(new BigDecimal("11.000"), row.closingQuantity());
        assertEquals(new BigDecimal("110.00"), row.closingAmount());
        assertEquals(new BigDecimal("110.00"), report.totalClosingAmount());

        ReportDtos.MonthlyReport previous = reportService.monthly(current.minusMonths(1).toString());
        ReportDtos.Row previousRow = previous.rows().stream()
                .filter(item -> item.productId().equals(product.id()))
                .findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("5.000"), previousRow.inboundQuantity());
        assertEquals(new BigDecimal("5.000"), previousRow.closingQuantity());
        assertEquals(new BigDecimal("50.00"), previousRow.closingAmount());

        List<ReportDtos.TrendPoint> trend = reportService.trend(6);
        assertEquals(6, trend.size());
        assertEquals(current.toString(), trend.get(5).month());
        assertThrows(BusinessException.class, () -> reportService.monthly("2026/12"));
        assertThrows(BusinessException.class, () -> reportService.trend(0));
    }

    @Test
    void dashboardAggregatesInventoryPendingDocumentsAlertsAndTrend() {
        ProductDtos.Response product = createProduct("MAT-701", "5", "10", "20.00");
        inboundService.create(new InboundDtos.CreateRequest(
                "供应商", null, "制单员",
                List.of(new InboundDtos.LineRequest(
                        product.id(), BigDecimal.ONE, new BigDecimal("20"), null
                ))
        ));
        createOutbound(product.id(), "1", "30");
        stocktakeService.create(new StocktakeDtos.CreateRequest(
                LocalDate.now(), null, "盘点员",
                List.of(new StocktakeDtos.ItemRequest(product.id(), new BigDecimal("5")))
        ));

        DashboardDtos.DashboardView dashboard = dashboardService.load();
        assertEquals(1, dashboard.activeProducts());
        assertEquals(new BigDecimal("5.000"), dashboard.totalStockQuantity());
        assertEquals(new BigDecimal("100.00"), dashboard.totalStockValue());
        assertEquals(1, dashboard.lowStockProducts());
        assertEquals(1, dashboard.draftInboundOrders());
        assertEquals(1, dashboard.draftOutboundOrders());
        assertEquals(1, dashboard.draftStocktakeOrders());
        assertEquals(1, dashboard.openAlerts().size());
        assertFalse(dashboard.recentMovements().isEmpty());
        assertEquals(6, dashboard.trend().size());
    }

    private Callable<Boolean> approvalTask(Long orderId, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("并发测试启动超时");
            }
            try {
                outboundService.approve(orderId, new DocumentRequests.ActionRequest("并发审核员"));
                return true;
            } catch (BusinessException ex) {
                assertTrue(ex.getMessage().contains("库存不足"));
                return false;
            }
        };
    }
}
