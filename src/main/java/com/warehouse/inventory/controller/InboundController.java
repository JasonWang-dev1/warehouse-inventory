package com.warehouse.inventory.controller;

import com.warehouse.inventory.common.Result;
import com.warehouse.inventory.dto.DocumentRequests;
import com.warehouse.inventory.dto.InboundDtos;
import com.warehouse.inventory.model.DocumentStatus;
import com.warehouse.inventory.service.InboundService;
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
@RequestMapping("/api/inbound-orders")
public class InboundController {
    private final InboundService inboundService;

    public InboundController(InboundService inboundService) {
        this.inboundService = inboundService;
    }

    @GetMapping
    public Result<List<InboundDtos.OrderView>> list(
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(required = false) String keyword) {
        return Result.ok(inboundService.list(status, keyword));
    }

    @GetMapping("/{id}")
    public Result<InboundDtos.OrderView> get(@PathVariable Long id) {
        return Result.ok(inboundService.get(id));
    }

    @PostMapping
    public Result<InboundDtos.OrderView> create(@Valid @RequestBody InboundDtos.CreateRequest request) {
        return Result.ok("入库单登记成功", inboundService.create(request));
    }

    @PostMapping("/{id}/approve")
    public Result<InboundDtos.OrderView> approve(
            @PathVariable Long id,
            @Valid @RequestBody DocumentRequests.ActionRequest request) {
        return Result.ok("入库单审核成功，库存已更新", inboundService.approve(id, request));
    }

    @PostMapping("/{id}/cancel")
    public Result<InboundDtos.OrderView> cancel(
            @PathVariable Long id,
            @Valid @RequestBody DocumentRequests.CancelRequest request) {
        return Result.ok("入库单已撤销", inboundService.cancel(id, request));
    }
}
