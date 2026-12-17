package com.warehouse.inventory.service;

import com.warehouse.inventory.common.ValueUtils;
import com.warehouse.inventory.dto.ReportDtos;
import com.warehouse.inventory.exception.BusinessException;
import com.warehouse.inventory.model.MonthlyInventoryRow;
import com.warehouse.inventory.repository.ReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
public class ReportService {
    private final ReportRepository reportRepository;

    public ReportService(ReportRepository reportRepository) {
        this.reportRepository = reportRepository;
    }

    @Transactional(readOnly = true)
    public ReportDtos.MonthlyReport monthly(String monthText) {
        if (monthText == null || monthText.isBlank()) {
            throw new BusinessException("请选择报表月份");
        }
        YearMonth month;
        try {
            month = YearMonth.parse(monthText.trim());
        } catch (DateTimeParseException ex) {
            throw new BusinessException("月份格式应为 YYYY-MM");
        }
        return buildMonthly(month);
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.TrendPoint> trend(int months) {
        if (months < 1 || months > 24) {
            throw new BusinessException("趋势月份数必须在 1 到 24 之间");
        }
        YearMonth current = YearMonth.now();
        List<ReportDtos.TrendPoint> result = new ArrayList<>();
        for (int offset = months - 1; offset >= 0; offset--) {
            YearMonth month = current.minusMonths(offset);
            ReportDtos.MonthlyReport report = buildMonthly(month);
            result.add(new ReportDtos.TrendPoint(
                    report.month(), report.totalInboundQuantity(),
                    report.totalOutboundQuantity(), report.totalClosingAmount()
            ));
        }
        return result;
    }

    private ReportDtos.MonthlyReport buildMonthly(YearMonth month) {
        LocalDateTime start = month.atDay(1).atStartOfDay();
        LocalDateTime endExclusive = month.plusMonths(1).atDay(1).atStartOfDay();
        List<MonthlyInventoryRow> source = reportRepository.monthlyRows(start, endExclusive);
        List<ReportDtos.Row> rows = new ArrayList<>();

        BigDecimal totalOpening = BigDecimal.ZERO.setScale(3);
        BigDecimal totalInbound = BigDecimal.ZERO.setScale(3);
        BigDecimal totalOutbound = BigDecimal.ZERO.setScale(3);
        BigDecimal totalClosing = BigDecimal.ZERO.setScale(3);
        BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);

        for (MonthlyInventoryRow item : source) {
            BigDecimal opening = ValueUtils.quantity(item.openingQuantity());
            BigDecimal inbound = ValueUtils.quantity(item.inboundQuantity());
            BigDecimal outbound = ValueUtils.quantity(item.outboundQuantity());
            BigDecimal closing = ValueUtils.quantity(opening.add(inbound).subtract(outbound));
            BigDecimal closingAmount = ValueUtils.money(closing.multiply(ValueUtils.unitCost(item.unitCost())));
            rows.add(new ReportDtos.Row(
                    item.productId(), item.productCode(), item.productName(), item.specification(),
                    item.unit(), ValueUtils.unitCost(item.unitCost()), opening, inbound, outbound,
                    closing, closingAmount
            ));
            totalOpening = totalOpening.add(opening);
            totalInbound = totalInbound.add(inbound);
            totalOutbound = totalOutbound.add(outbound);
            totalClosing = totalClosing.add(closing);
            totalAmount = totalAmount.add(closingAmount);
        }

        LocalDate startDate = month.atDay(1);
        LocalDate endDate = month.atEndOfMonth();
        return new ReportDtos.MonthlyReport(
                month.toString(), startDate, endDate, LocalDateTime.now(), rows,
                ValueUtils.quantity(totalOpening), ValueUtils.quantity(totalInbound),
                ValueUtils.quantity(totalOutbound), ValueUtils.quantity(totalClosing),
                ValueUtils.money(totalAmount)
        );
    }
}
