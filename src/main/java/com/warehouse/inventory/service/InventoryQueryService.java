package com.warehouse.inventory.service;

import com.warehouse.inventory.common.PageResult;
import com.warehouse.inventory.dto.AlertDtos;
import com.warehouse.inventory.dto.MovementDtos;
import com.warehouse.inventory.exception.BusinessException;
import com.warehouse.inventory.model.MovementType;
import com.warehouse.inventory.repository.StockMovementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 库存流水分页查询与预警查询服务。
 * 日期筛选使用 [from, to + 1 day) 区间，保证结束日期当天的数据也被包含。
 */
@Service
public class InventoryQueryService {
    private final StockMovementRepository movementRepository;
    private final AlertService alertService;

    public InventoryQueryService(StockMovementRepository movementRepository, AlertService alertService) {
        this.movementRepository = movementRepository;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public PageResult<MovementDtos.View> searchMovements(Long productId, MovementType type,
                                                         LocalDate from, LocalDate to,
                                                         int page, int size) {
        if (page < 1) {
            throw new BusinessException("页码必须大于等于 1");
        }
        if (size < 1 || size > 100) {
            throw new BusinessException("每页条数必须在 1 到 100 之间");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException("开始日期不能晚于结束日期");
        }
        // 前端传入的是日期，数据库保存的是时间戳，这里统一转换为左闭右开时间范围。
        LocalDateTime fromTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toTime = to == null ? null : to.plusDays(1).atStartOfDay();
        long total = movementRepository.count(productId, type, fromTime, toTime);
        List<MovementDtos.View> items = movementRepository
                .search(productId, type, fromTime, toTime, (page - 1) * size, size)
                .stream()
                .map(MovementDtos.View::from)
                .toList();
        return PageResult.of(items, total, page, size);
    }

    @Transactional(readOnly = true)
    public List<AlertDtos.View> listAlerts(boolean openOnly) {
        return alertService.list(openOnly).stream().map(AlertDtos.View::from).toList();
    }

    @Transactional
    public int scanAlerts() {
        return alertService.refreshAll();
    }
}
