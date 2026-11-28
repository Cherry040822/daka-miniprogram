package com.daka.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** 每天 00:05 结算前一天的日报 */
@Component
public class DailySettleJob {

    private static final Logger log = LoggerFactory.getLogger(DailySettleJob.class);

    private final ReportService reportService;

    public DailySettleJob(ReportService reportService) {
        this.reportService = reportService;
    }

    @Scheduled(cron = "0 5 0 * * ?", zone = "Asia/Shanghai")
    public void settleYesterday() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        try {
            int n = reportService.generateForDate(yesterday);
            log.info("结算 {} 日报，生成 {} 份", yesterday, n);
        } catch (Exception e) {
            log.error("日报结算失败 date=" + yesterday, e);
        }
    }
}
