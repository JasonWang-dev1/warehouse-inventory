package com.warehouse.inventory.service;

import com.warehouse.inventory.common.ValueUtils;
import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.OutboundDtos;
import com.warehouse.inventory.exception.BusinessException;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.model.MovementType;
import com.warehouse.inventory.model.OutboundOrder;
import com.warehouse.inventory.model.OutboundOrderItem;
import com.warehouse.inventory.model.Product;
import com.warehouse.inventory.repository.OutboundOrderRepository;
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
 * 出库单登记、审核与撤销。
 * 审核阶段通过数据库行锁串行化同一商品的扣减，确保库存不足时整单回滚。
 */
@Service
public class OutboundService {
    private final OutboundOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final AlertService alertService;

    public OutboundService(OutboundOrderRepository orderRepository,
                           ProductRepository productRepository,
                           StockMovementRepository movementRepository,
                           AlertService alertService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public List<OutboundDtos.OrderView> list(DocumentStatus status, String keyword) {
        return orderRepository.findAll(status, keyword).stream()
                .map(order -> OutboundDtos.OrderView.of(order, orderRepository.findItems(order.id())))
                .toList();
    }

    @Transactional(readOnly = true)
    public OutboundDtos.OrderView get(Long id) {
        OutboundOrder order = requireOrder(id, false);
        return OutboundDtos.OrderView.of(order, orderRepository.findItems(id));
    }

    @Transactional
    public OutboundDtos.OrderView create(OutboundDtos.CreateRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new BusinessException("出库单至少需要一条商品明细");
        }
        String recipient = requiredText(request.recipient(), "领用方不能为空");
        String createdBy = requiredText(request.createdBy(), "制单人不能为空");
        Set<Long> productIds = new HashSet<>();
        for (OutboundDtos.LineRequest line : request.items()) {
            validateLine(line);
            if (!productIds.add(line.productId())) {
                throw new BusinessException("同一张出库单不能重复选择同一商品");
            }
            Product product = requireProduct(line.productId());
            if (!product.isActive()) {
                throw new BusinessException("商品【" + product.getName() + "】已归档，不能登记出库");
            }
            // 登记阶段只做无锁预校验，改善交互；真正的并发安全校验发生在审核加锁之后。
            product.ensureCanDecrease(ValueUtils.quantity(line.quantity()));
        }

        LocalDateTime now = LocalDateTime.now();
        OutboundOrder header = new OutboundOrder(
                null, ValueUtils.documentNo("CK"), recipient, DocumentStatus.DRAFT,
                trimToNull(request.remark()), createdBy, now,
                null, null, null, null, null
        );
        long orderId = orderRepository.insert(header);
        for (OutboundDtos.LineRequest line : request.items()) {
            BigDecimal quantity = ValueUtils.quantity(line.quantity());
            BigDecimal unitPrice = ValueUtils.unitCost(line.unitPrice());
            BigDecimal amount = ValueUtils.money(quantity.multiply(unitPrice));
            orderRepository.insertItem(
                    orderId, line.productId(), quantity, unitPrice, amount, trimToNull(line.remark())
            );
        }
        return get(orderId);
    }

    /**
     * 审核出库单时对商品行加 FOR UPDATE 行锁，在同一事务内完成库存校验、
     * 扣减、流水写入和状态更新，任意明细库存不足都会回滚整张单据。
     */
    @Transactional
    public OutboundDtos.OrderView approve(Long id, DocumentRequests.ActionRequest request) {
        String operator = requiredText(request == null ? null : request.operator(), "审核人不能为空");
        OutboundOrder order = requireOrder(id, true);
        ensureDraft(order);
        List<OutboundOrderItem> items = sortedItems(id);
        List<Long> productIds = items.stream().map(OutboundOrderItem::productId).toList();
        LocalDateTime now = LocalDateTime.now();

        for (OutboundOrderItem item : items) {
            // 锁内重新读取库存，不能信任创建草稿时的库存快照。
            Product product = lockProduct(item.productId());
            if (!product.isActive()) {
                throw new BusinessException("商品【" + product.getName() + "】已归档，无法审核出库单");
            }
            BigDecimal before = product.getCurrentStock();
            product.decreaseStock(item.quantity());
            BigDecimal cost = product.getUnitCost();
            productRepository.updateInventory(product);
            // 出库成本取当前移动平均单位成本，销售单价仅保存在出库明细中用于业务金额统计。
            movementRepository.insert(
                    product.getId(), MovementType.OUTBOUND, item.quantity(), before,
                    product.getCurrentStock(), cost, ValueUtils.money(item.quantity().multiply(cost)),
                    "OUTBOUND_ORDER", order.orderNo(), now, "出库单审核出账"
            );
        }
        if (orderRepository.markApproved(id, operator, now) != 1) {
            throw new BusinessException("出库单状态已变化，请刷新后重试", HttpStatus.CONFLICT);
        }
        alertService.refreshForProductIds(productIds);
        return get(id);
    }

    @Transactional
    public OutboundDtos.OrderView cancel(Long id, DocumentRequests.CancelRequest request) {
        String operator = requiredText(request == null ? null : request.operator(), "操作人不能为空");
        OutboundOrder order = requireOrder(id, true);
        if (order.status() == DocumentStatus.CANCELLED) {
            throw new BusinessException("出库单已撤销，不能重复操作");
        }
        LocalDateTime now = LocalDateTime.now();
        String reason = trimToNull(request.reason());
        if (order.status() == DocumentStatus.APPROVED) {
            // 已审核出库单撤销会补回库存；按商品 ID 排序加锁可避免多明细并发死锁。
            List<OutboundOrderItem> items = sortedItems(id);
            List<Long> productIds = items.stream().map(OutboundOrderItem::productId).toList();
            for (OutboundOrderItem item : items) {
                Product product = lockProduct(item.productId());
                BigDecimal before = product.getCurrentStock();
                BigDecimal cost = product.getUnitCost();
                // 用当前平均成本补回，库存金额随数量回升，单位成本保持不变。
                product.increaseStock(item.quantity(), cost);
                productRepository.updateInventory(product);
                movementRepository.insert(
                        product.getId(), MovementType.OUTBOUND_REVERSAL, item.quantity(), before,
                        product.getCurrentStock(), cost, ValueUtils.money(item.quantity().multiply(cost)),
                        "OUTBOUND_ORDER", order.orderNo(), now,
                        reason == null ? "撤销已审核出库单" : "撤销出库单：" + reason
                );
            }
            if (orderRepository.markCancelled(id, operator, now, reason) != 1) {
                throw new BusinessException("出库单状态已变化，请刷新后重试", HttpStatus.CONFLICT);
            }
            alertService.refreshForProductIds(productIds);
        } else {
            if (orderRepository.markCancelled(id, operator, now, reason) != 1) {
                throw new BusinessException("出库单状态已变化，请刷新后重试", HttpStatus.CONFLICT);
            }
        }
        return get(id);
    }

    private void validateLine(OutboundDtos.LineRequest line) {
        if (line == null || line.productId() == null) {
            throw new BusinessException("出库明细商品不能为空");
        }
        if (line.quantity() == null || line.quantity().signum() <= 0) {
            throw new BusinessException("出库数量必须大于 0");
        }
        if (line.unitPrice() == null || line.unitPrice().signum() < 0) {
            throw new BusinessException("销售单价不能小于 0");
        }
    }

    private List<OutboundOrderItem> sortedItems(Long orderId) {
        List<OutboundOrderItem> items = orderRepository.findItems(orderId);
        if (items.isEmpty()) {
            throw new BusinessException("出库单没有商品明细");
        }
        return items.stream().sorted(Comparator.comparing(OutboundOrderItem::productId)).toList();
    }

    private OutboundOrder requireOrder(Long id, boolean forUpdate) {
        if (id == null) {
            throw new BusinessException("出库单编号不能为空");
        }
        return (forUpdate ? orderRepository.findByIdForUpdate(id) : orderRepository.findById(id))
                .orElseThrow(() -> new BusinessException("出库单不存在", HttpStatus.NOT_FOUND));
    }

    private Product requireProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new BusinessException("商品不存在", HttpStatus.NOT_FOUND));
    }

    private Product lockProduct(Long id) {
        // SELECT ... FOR UPDATE 会把当前事务与商品行绑定到提交或回滚。
        return productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException("商品不存在", HttpStatus.NOT_FOUND));
    }

    private void ensureDraft(OutboundOrder order) {
        if (order.status() != DocumentStatus.DRAFT) {
            throw new BusinessException("只有待审核的出库单可以审核");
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
