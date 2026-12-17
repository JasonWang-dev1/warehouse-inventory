package com.warehouse.inventory.service;

import com.warehouse.inventory.common.ValueUtils;
import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.InboundDtos;
import com.warehouse.inventory.exception.BusinessException;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.model.InboundOrder;
import com.warehouse.inventory.model.InboundOrderItem;
import com.warehouse.inventory.model.MovementType;
import com.warehouse.inventory.model.Product;
import com.warehouse.inventory.repository.InboundOrderRepository;
import com.warehouse.inventory.repository.ProductRepository;
import com.warehouse.inventory.repository.StockMovementRepository;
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
 * 入库单登记、审核与撤销。
 * 主表、明细、库存、流水和预警更新均在同一事务中完成。
 */
@Service
public class InboundService {
    private final InboundOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final AlertService alertService;

    public InboundService(InboundOrderRepository orderRepository,
                          ProductRepository productRepository,
                          StockMovementRepository movementRepository,
                          AlertService alertService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public List<InboundDtos.OrderView> list(DocumentStatus status, String keyword) {
        return orderRepository.findAll(status, keyword).stream()
                .map(order -> InboundDtos.OrderView.of(order, orderRepository.findItems(order.id())))
                .toList();
    }

    @Transactional(readOnly = true)
    public InboundDtos.OrderView get(Long id) {
        InboundOrder order = requireOrder(id, false);
        return InboundDtos.OrderView.of(order, orderRepository.findItems(id));
    }

    @Transactional
    public InboundDtos.OrderView create(InboundDtos.CreateRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new BusinessException("入库单至少需要一条商品明细");
        }
        String supplier = requiredText(request.supplier(), "供应商不能为空");
        String createdBy = requiredText(request.createdBy(), "制单人不能为空");
        Set<Long> productIds = new HashSet<>();
        for (InboundDtos.LineRequest line : request.items()) {
            validateLine(line);
            // 数据库明细表按 (order_id, product_id) 唯一，业务层先给出明确提示。
            if (!productIds.add(line.productId())) {
                throw new BusinessException("同一张入库单不能重复选择同一商品");
            }
            Product product = requireProduct(line.productId());
            if (!product.isActive()) {
                throw new BusinessException("商品【" + product.getName() + "】已归档，不能登记入库");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        InboundOrder header = new InboundOrder(
                null, ValueUtils.documentNo("RK"), supplier, DocumentStatus.DRAFT,
                trimToNull(request.remark()), createdBy, now,
                null, null, null, null, null
        );
        long orderId = orderRepository.insert(header);
        // 主表与全部明细共用一个事务，任意明细写入失败都会回滚整张草稿单。
        for (InboundDtos.LineRequest line : request.items()) {
            BigDecimal quantity = ValueUtils.quantity(line.quantity());
            BigDecimal unitCost = ValueUtils.unitCost(line.unitCost());
            BigDecimal amount = ValueUtils.money(quantity.multiply(unitCost));
            orderRepository.insertItem(
                    orderId, line.productId(), quantity, unitCost, amount, trimToNull(line.remark())
            );
        }
        return get(orderId);
    }

    @Transactional
    public InboundDtos.OrderView approve(Long id, DocumentRequests.ActionRequest request) {
        String operator = requiredText(request == null ? null : request.operator(), "审核人不能为空");
        // 锁定单据主表后再判断状态，防止同一入库单被并发审核两次。
        InboundOrder order = requireOrder(id, true);
        ensureDraft(order);
        List<InboundOrderItem> items = sortedItems(id);
        LocalDateTime now = LocalDateTime.now();
        List<Long> productIds = items.stream().map(InboundOrderItem::productId).toList();

        for (InboundOrderItem item : items) {
            // 多商品单据按商品 ID 固定顺序加行锁，避免与出库/盘点事务交叉等待。
            Product product = lockProduct(item.productId());
            if (!product.isActive()) {
                throw new BusinessException("商品【" + product.getName() + "】已归档，无法审核入库单");
            }
            BigDecimal before = product.getCurrentStock();
            product.increaseStock(item.quantity(), item.unitCost());
            productRepository.updateInventory(product);
            // 流水保存变动前后库存，便于月报和追溯任意一次库存变化。
            movementRepository.insert(
                    product.getId(), MovementType.INBOUND, item.quantity(), before,
                    product.getCurrentStock(), item.unitCost(), item.amount(),
                    "INBOUND_ORDER", order.orderNo(), now, "入库单审核入账"
            );
        }
        // 条件更新失败说明状态已被其他请求改变，抛出冲突并回滚此前库存更新。
        if (orderRepository.markApproved(id, operator, now) != 1) {
            throw new BusinessException("入库单状态已变化，请刷新后重试", HttpStatus.CONFLICT);
        }
        alertService.refreshForProductIds(productIds);
        return get(id);
    }

    @Transactional
    public InboundDtos.OrderView cancel(Long id, DocumentRequests.CancelRequest request) {
        String operator = requiredText(request == null ? null : request.operator(), "操作人不能为空");
        InboundOrder order = requireOrder(id, true);
        if (order.status() == DocumentStatus.CANCELLED) {
            throw new BusinessException("入库单已撤销，不能重复操作");
        }
        LocalDateTime now = LocalDateTime.now();
        String reason = trimToNull(request.reason());
        if (order.status() == DocumentStatus.APPROVED) {
            // 已审核入库单撤销必须反向扣回库存，库存已被消耗时整单回滚拒绝撤销。
            List<InboundOrderItem> items = sortedItems(id);
            List<Long> productIds = items.stream().map(InboundOrderItem::productId).toList();
            for (InboundOrderItem item : items) {
                Product product = lockProduct(item.productId());
                BigDecimal before = product.getCurrentStock();
                product.decreaseStock(item.quantity());
                // 入库撤销按当前移动平均成本冲回，不再重算更早批次的历史成本。
                BigDecimal reversalCost = product.getUnitCost();
                productRepository.updateInventory(product);
                movementRepository.insert(
                        product.getId(), MovementType.INBOUND_REVERSAL, item.quantity(), before,
                        product.getCurrentStock(), reversalCost,
                        ValueUtils.money(item.quantity().multiply(reversalCost)),
                        "INBOUND_ORDER", order.orderNo(), now,
                        reason == null ? "撤销已审核入库单" : "撤销入库单：" + reason
                );
            }
            if (orderRepository.markCancelled(id, operator, now, reason) != 1) {
                throw new BusinessException("入库单状态已变化，请刷新后重试", HttpStatus.CONFLICT);
            }
            alertService.refreshForProductIds(productIds);
        } else {
            // 待审核草稿撤销不涉及库存，只更新单据状态。
            if (orderRepository.markCancelled(id, operator, now, reason) != 1) {
                throw new BusinessException("入库单状态已变化，请刷新后重试", HttpStatus.CONFLICT);
            }
        }
        return get(id);
    }

    private void validateLine(InboundDtos.LineRequest line) {
        if (line == null || line.productId() == null) {
            throw new BusinessException("入库明细商品不能为空");
        }
        if (line.quantity() == null || line.quantity().signum() <= 0) {
            throw new BusinessException("入库数量必须大于 0");
        }
        if (line.unitCost() == null || line.unitCost().signum() < 0) {
            throw new BusinessException("入库单价不能小于 0");
        }
    }

    private List<InboundOrderItem> sortedItems(Long orderId) {
        List<InboundOrderItem> items = orderRepository.findItems(orderId);
        if (items.isEmpty()) {
            throw new BusinessException("入库单没有商品明细");
        }
        // 多张单据包含多个商品时，始终按商品 ID 升序加锁，避免交叉等待。
        return items.stream().sorted(Comparator.comparing(InboundOrderItem::productId)).toList();
    }

    private InboundOrder requireOrder(Long id, boolean forUpdate) {
        if (id == null) {
            throw new BusinessException("入库单编号不能为空");
        }
        return (forUpdate ? orderRepository.findByIdForUpdate(id) : orderRepository.findById(id))
                .orElseThrow(() -> new BusinessException("入库单不存在", HttpStatus.NOT_FOUND));
    }

    private Product requireProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new BusinessException("商品不存在", HttpStatus.NOT_FOUND));
    }

    private Product lockProduct(Long id) {
        return productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException("商品不存在", HttpStatus.NOT_FOUND));
    }

    private void ensureDraft(InboundOrder order) {
        if (order.status() != DocumentStatus.DRAFT) {
            throw new BusinessException("只有待审核的入库单可以审核");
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
