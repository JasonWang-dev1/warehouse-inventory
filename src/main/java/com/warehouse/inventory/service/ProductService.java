package com.warehouse.inventory.service;

import com.warehouse.inventory.common.ValueUtils;
import com.warehouse.inventory.dto.ProductDtos;
import com.warehouse.inventory.exception.BusinessException;
import com.warehouse.inventory.model.MovementType;
import com.warehouse.inventory.model.Product;
import com.warehouse.inventory.repository.InboundOrderRepository;
import com.warehouse.inventory.repository.OutboundOrderRepository;
import com.warehouse.inventory.repository.ProductRepository;
import com.warehouse.inventory.repository.StockMovementRepository;
import com.warehouse.inventory.repository.StocktakeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * 商品档案业务入口。
 * 负责编码唯一性、期初库存建账、安全库存变更和商品启停，库存数量本身由 Product 领域方法维护。
 */
@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final InboundOrderRepository inboundOrderRepository;
    private final OutboundOrderRepository outboundOrderRepository;
    private final StocktakeRepository stocktakeRepository;
    private final AlertService alertService;

    public ProductService(ProductRepository productRepository,
                          StockMovementRepository movementRepository,
                          InboundOrderRepository inboundOrderRepository,
                          OutboundOrderRepository outboundOrderRepository,
                          StocktakeRepository stocktakeRepository,
                          AlertService alertService) {
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.inboundOrderRepository = inboundOrderRepository;
        this.outboundOrderRepository = outboundOrderRepository;
        this.stocktakeRepository = stocktakeRepository;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public List<ProductDtos.Response> list(String keyword, Boolean active) {
        return productRepository.search(keyword, active).stream()
                .map(ProductDtos.Response::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductDtos.Response get(Long id) {
        return ProductDtos.Response.from(requireProduct(id));
    }

    @Transactional
    public ProductDtos.Response create(ProductDtos.CreateRequest request) {
        if (request == null) {
            throw new BusinessException("商品信息不能为空");
        }
        String code = normalizeCode(request.code());
        ensureCodeUnique(code, null);

        BigDecimal safetyStock = ValueUtils.quantity(request.safetyStock());
        BigDecimal initialStock = ValueUtils.quantity(request.initialStock());
        BigDecimal unitCost = ValueUtils.unitCost(request.unitCost());
        Product product = Product.create(
                code, request.name(), request.specification(), request.unit(),
                safetyStock, initialStock, unitCost
        );
        productRepository.insert(product);

        // 期初库存与商品档案在同一事务内写入，确保“有库存必有来源流水”。
        if (initialStock.signum() > 0) {
            BigDecimal amount = ValueUtils.money(initialStock.multiply(unitCost));
            movementRepository.insert(
                    product.getId(), MovementType.INITIAL, initialStock,
                    BigDecimal.ZERO.setScale(3), initialStock, unitCost, amount,
                    "PRODUCT", product.getCode(), product.getCreatedAt(), "商品建档期初库存"
            );
        }
        // 安全库存可能在建立档案或修改档案后触发预警，因此立即刷新该商品预警状态。
        alertService.refreshForProductIds(List.of(product.getId()));
        return ProductDtos.Response.from(requireProduct(product.getId()));
    }

    @Transactional
    public ProductDtos.Response update(Long id, ProductDtos.UpdateRequest request) {
        if (request == null) {
            throw new BusinessException("商品信息不能为空");
        }
        Product product = requireProduct(id);
        String code = normalizeCode(request.code());
        ensureCodeUnique(code, id);
        product.changeProfile(
                code, request.name(), request.specification(), request.unit(),
                ValueUtils.quantity(request.safetyStock())
        );
        productRepository.updateProfile(product);
        alertService.refreshForProductIds(List.of(id));
        return ProductDtos.Response.from(requireProduct(id));
    }

    @Transactional
    public void archive(Long id) {
        Product product = requireProduct(id);
        // 领域层先阻止有库存商品归档，业务层再阻止存在待审核单据的商品归档。
        product.archive();
        if (inboundOrderRepository.existsDraftByProductId(id)
                || outboundOrderRepository.existsDraftByProductId(id)
                || stocktakeRepository.existsDraftByProductId(id)) {
            throw new BusinessException("该商品存在未审核单据，不能删除商品档案");
        }
        productRepository.updateActive(id, false);
        // 商品归档后不再参与预警，刷新状态可将原有 OPEN 预警关闭。
        alertService.refreshForProductIds(List.of(id));
    }

    @Transactional
    public ProductDtos.Response restore(Long id) {
        Product product = requireProduct(id);
        product.activate();
        productRepository.updateActive(id, true);
        alertService.refreshForProductIds(List.of(id));
        return ProductDtos.Response.from(requireProduct(id));
    }

    private Product requireProduct(Long id) {
        if (id == null) {
            throw new BusinessException("商品编号不能为空");
        }
        return productRepository.findById(id)
                .orElseThrow(() -> new BusinessException("商品不存在", HttpStatus.NOT_FOUND));
    }

    private void ensureCodeUnique(String code, Long excludeId) {
        if (productRepository.existsByCode(code, excludeId)) {
            throw new BusinessException("商品编码【" + code + "】已存在");
        }
    }

    private String normalizeCode(String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException("商品编码不能为空");
        }
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
