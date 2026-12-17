package com.warehouse.inventory.controller;

import com.warehouse.inventory.common.Result;
import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.StocktakeDtos;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.service.StocktakeService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/stocktakes")
public class StocktakeController {
    private final StocktakeService stocktakeService;

    public StocktakeController(StocktakeService stocktakeService) {
        this.stocktakeService = stocktakeService;
    }

    @GetMapping
    public Result<List<StocktakeDtos.OrderView>> list(
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(required = false) String keyword) {
        return Result.ok(stocktakeService.list(status, keyword));
    }

    @GetMapping("/{id}")
    public Result<StocktakeDtos.OrderView> get(@PathVariable Long id) {
        return Result.ok(stocktakeService.get(id));
    }

    @PostMapping
    public Result<StocktakeDtos.OrderView> create(@Valid @RequestBody StocktakeDtos.CreateRequest request) {
        return Result.ok("盘点单创建成功，差异已自动计算", stocktakeService.create(request));
    }

    @PostMapping("/{id}/approve")
    public Result<StocktakeDtos.OrderView> approve(
            @PathVariable Long id,
            @Valid @RequestBody DocumentRequests.ActionRequest request) {
        return Result.ok("盘点单审核成功，库存已按实盘数量调整", stocktakeService.approve(id, request));
    }

    @PostMapping("/{id}/cancel")
    public Result<StocktakeDtos.OrderView> cancel(
            @PathVariable Long id,
            @Valid @RequestBody DocumentRequests.CancelRequest request) {
        return Result.ok("盘点单已撤销", stocktakeService.cancel(id, request));
    }
}
