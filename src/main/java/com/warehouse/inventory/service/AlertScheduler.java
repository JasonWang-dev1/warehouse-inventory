package com.warehouse.inventory.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class AlertScheduler {
    private static final Logger log = LoggerFactory.getLogger(AlertScheduler.class);

    private final AlertService alertService;

    public AlertScheduler(AlertService alertService) {
        this.alertService = alertService;
    }

    @Scheduled(
            fixedDelayString = "${app.alert.scan-interval-ms:60000}",
            initialDelayString = "${app.alert.initial-delay-ms:30000}"
    )
    public void scan() {
        try {
            int count = alertService.refreshAll();
            if (count > 0) {
                log.info("库存预警扫描完成，当前有 {} 个低库存商品", count);
            }
        } catch (RuntimeException ex) {
            log.error("库存预警扫描失败", ex);
        }
    }
}
