package com.warehouse.inventory.service;

import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.InboundDtos;
import com.warehouse.inventory.dto.OutboundDtos;
import com.warehouse.inventory.dto.ProductDtos;
import com.warehouse.inventory.dto.StocktakeDtos;
import com.warehouse.inventory.repository.ProductRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@ConditionalOnProperty(name = "app.seed-data.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataService {
    private final ProductRepository productRepository;
    private final ProductService productService;
    private final InboundService inboundService;
    private final OutboundService outboundService;
    private final StocktakeService stocktakeService;
    private final AuthService authService;

    public DemoDataService(ProductRepository productRepository,
                           ProductService productService,
                           InboundService inboundService,
                           OutboundService outboundService,
                           StocktakeService stocktakeService,
                           AuthService authService) {
        this.productRepository = productRepository;
        this.productService = productService;
        this.inboundService = inboundService;
        this.outboundService = outboundService;
        this.stocktakeService = stocktakeService;
        this.authService = authService;
    }

    public void ensureDemoAccount() {
        authService.ensureDemoAccount();
    }

    @Transactional
    public boolean seedIfEmpty() {
        if (!productRepository.search(null, null).isEmpty()) {
            return false;
        }
        ProductDtos.Response steel = createProduct("MAT-001", "冷轧钢板", "Q235 / 1.5mm", "张",
                "30", "20", "168.00");
        ProductDtos.Response bolt = createProduct("MAT-002", "六角螺栓", "M8×30 / 304不锈钢", "盒",
                "60", "100", "26.50");
        ProductDtos.Response carton = createProduct("MAT-003", "五层瓦楞纸箱", "600×400×400mm", "个",
                "120", "160", "8.20");
        ProductDtos.Response oil = createProduct("MAT-004", "工业齿轮油", "L-CKC 220 / 20L", "桶",
                "18", "24", "235.00");
        ProductDtos.Response inverter = createProduct("MAT-005", "通用变频器", "2.2kW / 三相380V", "台",
                "8", "4", "1280.00");
        ProductDtos.Response turnoverBox = createProduct("MAT-006", "防静电周转箱", "600×400×280mm", "个",
                "40", "75", "46.00");
        createProduct("MAT-007", "PP打包带", "宽12mm / 约3kg", "卷",
                "50", "35", "18.00");

        InboundDtos.OrderView inbound = inboundService.create(new InboundDtos.CreateRequest(
                "华东工业物资", "常规补货批次", "系统初始化",
                List.of(
                        line(steel.id(), "40", "175.00", "热轧板补货"),
                        line(bolt.id(), "80", "27.10", null),
                        line(carton.id(), "100", "8.40", null),
                        line(inverter.id(), "3", "1280.50", "紧急补货")
                )
        ));
        inboundService.approve(inbound.order().id(), new DocumentRequests.ActionRequest("系统初始化"));

        OutboundDtos.OrderView outbound = outboundService.create(new OutboundDtos.CreateRequest(
                "装配一车间", "生产领料", "系统初始化",
                List.of(
                        outLine(bolt.id(), "35", "34.00", "装配工单 A-1208"),
                        outLine(carton.id(), "70", "10.50", null),
                        outLine(oil.id(), "5", "280.00", "设备保养"),
                        outLine(inverter.id(), "1", "1650.00", null)
                )
        ));
        outboundService.approve(outbound.order().id(), new DocumentRequests.ActionRequest("系统初始化"));

        inboundService.create(new InboundDtos.CreateRequest(
                "华东钢材", "待质检后入库", "系统初始化",
                List.of(line(steel.id(), "12", "172.00", null))
        ));
        outboundService.create(new OutboundDtos.CreateRequest(
                "装配二车间", "待生产计划确认", "系统初始化",
                List.of(outLine(bolt.id(), "20", "35.00", null))
        ));
        stocktakeService.create(new StocktakeDtos.CreateRequest(
                LocalDate.now(), "月末循环盘点", "系统初始化",
                List.of(
                        stocktakeItem(oil.id(), "18.5"),
                        stocktakeItem(turnoverBox.id(), "74.5")
                )
        ));
        return true;
    }

    private ProductDtos.Response createProduct(String code, String name, String specification, String unit,
                                               String safetyStock, String initialStock, String unitCost) {
        return productService.create(new ProductDtos.CreateRequest(
                code, name, specification, unit,
                new BigDecimal(safetyStock), new BigDecimal(initialStock), new BigDecimal(unitCost)
        ));
    }

    private InboundDtos.LineRequest line(Long productId, String quantity, String unitCost, String remark) {
        return new InboundDtos.LineRequest(productId, new BigDecimal(quantity), new BigDecimal(unitCost), remark);
    }

    private OutboundDtos.LineRequest outLine(Long productId, String quantity, String unitPrice, String remark) {
        return new OutboundDtos.LineRequest(productId, new BigDecimal(quantity), new BigDecimal(unitPrice), remark);
    }

    private StocktakeDtos.ItemRequest stocktakeItem(Long productId, String actualQuantity) {
        return new StocktakeDtos.ItemRequest(productId, new BigDecimal(actualQuantity));
    }
}
