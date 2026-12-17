package com.warehouse.inventory.controller;

import com.warehouse.inventory.common.PageResult;
import com.warehouse.inventory.common.Result;
import com.warehouse.inventory.dto.AlertDtos;
import com.warehouse.inventory.dto.MovementDtos;
import com.warehouse.inventory.model.MovementType;
import com.warehouse.inventory.service.InventoryQueryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class InventoryController {
    private final InventoryQueryService inventoryQueryService;

    public InventoryController(InventoryQueryService inventoryQueryService) {
        this.inventoryQueryService = inventoryQueryService;
    }

    @GetMapping("/movements")
    public Result<PageResult<MovementDtos.View>> movements(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) MovementType businessType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return Result.ok(inventoryQueryService.searchMovements(
                productId, businessType, from, to, page, size
        ));
    }

    @GetMapping("/alerts")
    public Result<List<AlertDtos.View>> alerts(
            @RequestParam(defaultValue = "false") boolean openOnly) {
        return Result.ok(inventoryQueryService.listAlerts(openOnly));
    }

    @PostMapping("/alerts/scan")
    public Result<Integer> scanAlerts() {
        return Result.ok("库存预警扫描完成", inventoryQueryService.scanAlerts());
    }
}
