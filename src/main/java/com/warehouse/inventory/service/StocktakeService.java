package com.warehouse.inventory.service;

import com.warehouse.inventory.common.ValueUtils;
import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.StocktakeDtos;
import com.warehouse.inventory.exception.BusinessException;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.model.MovementType;
import com.warehouse.inventory.model.Product;
import com.warehouse.inventory.model.StocktakeItem;
import com.warehouse.inventory.model.StocktakeOrder;
import com.warehouse.inventory.repository.ProductRepository;
import com.warehouse.inventory.repository.StockMovementRepository;
import com.warehouse.inventory.repository.StocktakeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 库存盘点业务。
 * 创建时记录账面快照与实盘差异，审核时按最新账面库存重新计算并校准。
 */
@Service
public class StocktakeService {
    private final StocktakeRepository stocktakeRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final AlertService alertService;

    public StocktakeService(StocktakeRepository stocktakeRepository,
                            ProductRepository productRepository,
                            StockMovementRepository movementRepository,
                            AlertService alertService) {
        this.stocktakeRepository = stocktakeRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public List<StocktakeDtos.OrderView> list(DocumentStatus status, String keyword) {
        return stocktakeRepository.findAll(status, keyword).stream()
                .map(order -> StocktakeDtos.OrderView.of(order, stocktakeRepository.findItems(order.id())))
                .toList();
    }

    @Transactional(readOnly = true)
    public StocktakeDtos.OrderView get(Long id) {
        StocktakeOrder order = requireOrder(id, false);
        return StocktakeDtos.OrderView.of(order, stocktakeRepository.findItems(id));
    }

    @Transactional
    public StocktakeDtos.OrderView create(StocktakeDtos.CreateRequest request) {
        if (request == null || request.countDate() == null) {
            throw new BusinessException("盘点日期不能为空");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new BusinessException("盘点单至少需要一条商品明细");
        }
        String createdBy = requiredText(request.createdBy(), "盘点人不能为空");
        Set<Long> productIds = new HashSet<>();
        for (StocktakeDtos.ItemRequest item : request.items()) {
            if (item == null || item.productId() == null) {
                throw new BusinessException("盘点商品不能为空");
            }
            if (item.actualQuantity() == null || item.actualQuantity().signum() < 0) {
                throw new BusinessException("实盘数量不能小于 0");
            }
            if (!productIds.add(item.productId())) {
                throw new BusinessException("同一张盘点单不能重复选择同一商品");
            }
            Product product = requireProduct(item.productId());
            if (!product.isActive()) {
                throw new BusinessException("商品【" + product.getName() + "】已归档，不能盘点");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        StocktakeOrder header = new StocktakeOrder(
                null, ValueUtils.documentNo("PD"), request.countDate(), DocumentStatus.DRAFT,
                trimToNull(request.remark()), createdBy, now,
                null, null, null, null, null
        );
        long stocktakeId = stocktakeRepository.insert(header);
        // 草稿阶段记录账面快照，便于审核前查看当时计算结果。
        for (StocktakeDtos.ItemRequest item : request.items()) {
            Product product = requireProduct(item.productId());
            BigDecimal book = ValueUtils.quantity(product.getCurrentStock());
            BigDecimal actual = ValueUtils.quantity(item.actualQuantity());
            BigDecimal difference = ValueUtils.quantity(actual.subtract(book));
            stocktakeRepository.insertItem(stocktakeId, item.productId(), book, actual, difference);
        }
        return get(stocktakeId);
    }

    /**
     * 审核盘点单时以加锁后的最新账面库存重新计算差异，再把库存校准到实盘值。
     */
    @Transactional
    public StocktakeDtos.OrderView approve(Long id, DocumentRequests.ActionRequest request) {
        String operator = requiredText(request == null ? null : request.operator(), "审核人不能为空");
        StocktakeOrder order = requireOrder(id, true);
        ensureDraft(order, "只有待审核的盘点单可以审核");
        List<StocktakeItem> items = sortedItems(id);
        List<Long> productIds = items.stream().map(StocktakeItem::productId).toList();
        LocalDateTime now = LocalDateTime.now();

        for (StocktakeItem item : items) {
            // 创建单据后可能又发生出入库，因此审核时必须在行锁内重新读取最新账面库存。
            Product product = lockProduct(item.productId());
            if (!product.isActive()) {
                throw new BusinessException("商品【" + product.getName() + "】已归档，无法审核盘点单");
            }
            BigDecimal before = product.getCurrentStock();
            BigDecimal actual = ValueUtils.quantity(item.actualQuantity());
            BigDecimal difference = product.reconcileTo(actual);
            difference = ValueUtils.quantity(difference);
            productRepository.updateInventory(product);
            stocktakeRepository.updateItemQuantities(item.id(), before, actual, difference);
            if (difference.signum() != 0) {
                // 正差异生成盘盈流水，负差异生成盘亏流水；零差异只校准不生成流水。
                MovementType type = difference.signum() > 0
                        ? MovementType.STOCKTAKE_GAIN
                        : MovementType.STOCKTAKE_LOSS;
                BigDecimal quantity = difference.abs();
                BigDecimal cost = product.getUnitCost();
                movementRepository.insert(
                        product.getId(), type, quantity, before, product.getCurrentStock(),
                        cost, ValueUtils.money(quantity.multiply(cost)),
                        "STOCKTAKE", order.orderNo(), now, "盘点单审核调整库存"
                );
            }
        }
        if (stocktakeRepository.markApproved(id, operator, now) != 1) {
            throw new BusinessException("盘点单状态已变化，请刷新后重试", HttpStatus.CONFLICT);
        }
        alertService.refreshForProductIds(productIds);
        return get(id);
    }

    @Transactional
    public StocktakeDtos.OrderView cancel(Long id, DocumentRequests.CancelRequest request) {
        String operator = requiredText(request == null ? null : request.operator(), "操作人不能为空");
        StocktakeOrder order = requireOrder(id, true);
        // 已审核盘点会直接覆盖库存；若允许撤销，可能覆盖审核之后发生的正常出入库。
        ensureDraft(order, "只有待审核的盘点单可以撤销");
        String reason = request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
        if (stocktakeRepository.markCancelled(id, operator, LocalDateTime.now(), reason) != 1) {
            throw new BusinessException("盘点单状态已变化，请刷新后重试", HttpStatus.CONFLICT);
        }
        return get(id);
    }

    private List<StocktakeItem> sortedItems(Long stocktakeId) {
        List<StocktakeItem> items = stocktakeRepository.findItems(stocktakeId);
        if (items.isEmpty()) {
            throw new BusinessException("盘点单没有商品明细");
        }
        return items.stream().sorted(Comparator.comparing(StocktakeItem::productId)).toList();
    }

    private StocktakeOrder requireOrder(Long id, boolean forUpdate) {
        if (id == null) {
            throw new BusinessException("盘点单编号不能为空");
        }
        return (forUpdate ? stocktakeRepository.findByIdForUpdate(id) : stocktakeRepository.findById(id))
                .orElseThrow(() -> new BusinessException("盘点单不存在", HttpStatus.NOT_FOUND));
    }

    private Product requireProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new BusinessException("商品不存在", HttpStatus.NOT_FOUND));
    }

    private Product lockProduct(Long id) {
        return productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException("商品不存在", HttpStatus.NOT_FOUND));
    }

    private void ensureDraft(StocktakeOrder order, String message) {
        if (order.status() != DocumentStatus.DRAFT) {
            throw new BusinessException(message);
        }
    }

    private String requiredText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(message);
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
