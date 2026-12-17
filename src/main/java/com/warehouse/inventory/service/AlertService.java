package com.warehouse.inventory.service;

import com.warehouse.inventory.common.ValueUtils;
import com.warehouse.inventory.model.InventoryAlert;
import com.warehouse.inventory.model.Product;
import com.warehouse.inventory.repository.InventoryAlertRepository;
import com.warehouse.inventory.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Service
public class AlertService {
    private final ProductRepository productRepository;
    private final InventoryAlertRepository alertRepository;

    public AlertService(ProductRepository productRepository, InventoryAlertRepository alertRepository) {
        this.productRepository = productRepository;
        this.alertRepository = alertRepository;
    }

    @Transactional
    public int refreshAll() {
        LocalDateTime now = LocalDateTime.now();
        List<Product> products = productRepository.search(null, null);
        int openCount = 0;
        for (Product product : products) {
            syncAlert(product, alertRepository.findByProductId(product.getId()), now);
            if (product.isActive() && product.isLowStock()) {
                openCount++;
            }
        }
        return openCount;
    }

    @Transactional
    public void refreshForProductIds(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (Long productId : productIds.stream().distinct().toList()) {
            Optional<Product> product = productRepository.findById(productId);
            if (product.isPresent()) {
                syncAlert(product.get(), alertRepository.findByProductId(productId), now);
            }
        }
    }

    private void syncAlert(Product product, Optional<InventoryAlert> existing, LocalDateTime now) {
        boolean shouldAlert = product.isActive() && product.isLowStock();
        if (shouldAlert) {
            BigDecimal current = ValueUtils.quantity(product.getCurrentStock());
            BigDecimal safety = ValueUtils.quantity(product.getSafetyStock());
            BigDecimal shortage = ValueUtils.quantity(safety.subtract(current));
            // 建议补至两倍安全库存，既覆盖缺口，也保留下一次采购周期所需的安全余量。
            BigDecimal suggested = ValueUtils.quantity(safety.multiply(BigDecimal.valueOf(2)).subtract(current));
            if (existing.isEmpty()) {
                alertRepository.insert(product.getId(), current, safety, shortage, suggested, now);
            } else if ("OPEN".equals(existing.get().status())) {
                alertRepository.refreshOpen(product.getId(), current, safety, shortage, suggested, now);
            } else {
                alertRepository.reopen(product.getId(), current, safety, shortage, suggested, now);
            }
            return;
        }
        if (existing.isPresent() && "OPEN".equals(existing.get().status())) {
            alertRepository.resolve(
                    product.getId(),
                    ValueUtils.quantity(product.getCurrentStock()),
                    ValueUtils.quantity(product.getSafetyStock()),
                    now
            );
        }
    }

    @Transactional(readOnly = true)
    public List<InventoryAlert> list(boolean openOnly) {
        return openOnly ? alertRepository.findOpen() : alertRepository.findAll();
    }
}
