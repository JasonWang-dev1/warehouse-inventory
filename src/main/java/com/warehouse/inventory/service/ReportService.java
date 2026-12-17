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

/**
 * 月度进销存报表与仪表盘趋势计算。
 * 库存流水按方向汇总期初、本期入库和本期出库，再按流水恒等式计算期末库存。
 */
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
        // 从较早月份遍历到当前月，返回结果可直接作为前端图表的从左到右时间轴。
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
        // 使用左闭右开区间 [月初, 下月初)，避免月底最后一秒的数据被遗漏或重复统计。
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
            // 期末库存必须满足：期初 + 本期入库 - 本期出库。
            BigDecimal closing = ValueUtils.quantity(opening.add(inbound).subtract(outbound));
            // 库存金额按当前移动平均单位成本估值，便于和仪表盘库存金额口径保持一致。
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
