package com.warehouse.inventory;

import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.InboundDtos;
import com.warehouse.inventory.dto.OutboundDtos;
import com.warehouse.inventory.dto.ProductDtos;
import com.warehouse.inventory.service.AlertService;
import com.warehouse.inventory.service.AuthService;
import com.warehouse.inventory.service.DashboardService;
import com.warehouse.inventory.service.InboundService;
import com.warehouse.inventory.service.InventoryQueryService;
import com.warehouse.inventory.service.OutboundService;
import com.warehouse.inventory.service.ProductService;
import com.warehouse.inventory.service.ReportService;
import com.warehouse.inventory.service.StocktakeService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {
    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected ProductService productService;

    @Autowired
    protected InboundService inboundService;

    @Autowired
    protected OutboundService outboundService;

    @Autowired
    protected StocktakeService stocktakeService;

    @Autowired
    protected InventoryQueryService inventoryQueryService;

    @Autowired
    protected AlertService alertService;

    @Autowired
    protected ReportService reportService;

    @Autowired
    protected DashboardService dashboardService;

    @Autowired
    protected AuthService authService;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.update("DELETE FROM user_sessions");
        jdbcTemplate.update("DELETE FROM app_users");
        jdbcTemplate.update("DELETE FROM inventory_alerts");
        jdbcTemplate.update("DELETE FROM stock_movements");
        jdbcTemplate.update("DELETE FROM stocktake_items");
        jdbcTemplate.update("DELETE FROM stocktake_orders");
        jdbcTemplate.update("DELETE FROM outbound_order_items");
        jdbcTemplate.update("DELETE FROM outbound_orders");
        jdbcTemplate.update("DELETE FROM inbound_order_items");
        jdbcTemplate.update("DELETE FROM inbound_orders");
        jdbcTemplate.update("DELETE FROM products");
    }

    protected ProductDtos.Response createProduct(String code, String initialStock, String safetyStock) {
        return createProduct(code, initialStock, safetyStock, "10.00");
    }

    protected ProductDtos.Response createProduct(String code, String initialStock,
                                                 String safetyStock, String unitCost) {
        return productService.create(new ProductDtos.CreateRequest(
                code, "测试商品-" + code, "标准规格", "件",
                new BigDecimal(safetyStock), new BigDecimal(initialStock), new BigDecimal(unitCost)
        ));
    }

    protected InboundDtos.OrderView approveInbound(Long productId, String quantity, String unitCost) {
        InboundDtos.OrderView draft = inboundService.create(new InboundDtos.CreateRequest(
                "测试供应商", "测试入库", "测试员",
                List.of(new InboundDtos.LineRequest(
                        productId, new BigDecimal(quantity), new BigDecimal(unitCost), null
                ))
        ));
        return inboundService.approve(draft.order().id(), new DocumentRequests.ActionRequest("审核员"));
    }

    protected OutboundDtos.OrderView createOutbound(Long productId, String quantity, String unitPrice) {
        return outboundService.create(new OutboundDtos.CreateRequest(
                "测试领用方", "测试出库", "测试员",
                List.of(new OutboundDtos.LineRequest(
                        productId, new BigDecimal(quantity), new BigDecimal(unitPrice), null
                ))
        ));
    }
}
