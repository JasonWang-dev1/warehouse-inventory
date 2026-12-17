package com.warehouse.inventory.controller;

import com.warehouse.inventory.common.Result;
import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.OutboundDtos;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.service.OutboundService;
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
@RequestMapping("/api/outbound-orders")
public class OutboundController {
    private final OutboundService outboundService;

    public OutboundController(OutboundService outboundService) {
        this.outboundService = outboundService;
    }

    @GetMapping
    public Result<List<OutboundDtos.OrderView>> list(
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(required = false) String keyword) {
        return Result.ok(outboundService.list(status, keyword));
    }

    @GetMapping("/{id}")
    public Result<OutboundDtos.OrderView> get(@PathVariable Long id) {
        return Result.ok(outboundService.get(id));
    }

    @PostMapping
    public Result<OutboundDtos.OrderView> create(@Valid @RequestBody OutboundDtos.CreateRequest request) {
        return Result.ok("出库单登记成功", outboundService.create(request));
    }

    @PostMapping("/{id}/approve")
    public Result<OutboundDtos.OrderView> approve(
            @PathVariable Long id,
            @Valid @RequestBody DocumentRequests.ActionRequest request) {
        return Result.ok("出库单审核成功，库存已扣减", outboundService.approve(id, request));
    }

    @PostMapping("/{id}/cancel")
    public Result<OutboundDtos.OrderView> cancel(
            @PathVariable Long id,
            @Valid @RequestBody DocumentRequests.CancelRequest request) {
        return Result.ok("出库单已撤销", outboundService.cancel(id, request));
    }
}
