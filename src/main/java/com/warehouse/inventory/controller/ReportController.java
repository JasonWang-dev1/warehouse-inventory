package com.warehouse.inventory.controller;

import com.warehouse.inventory.common.Result;
import com.warehouse.inventory.dto.ReportDtos;
import com.warehouse.inventory.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/monthly")
    public Result<ReportDtos.MonthlyReport> monthly(@RequestParam String month) {
        return Result.ok(reportService.monthly(month));
    }
}
