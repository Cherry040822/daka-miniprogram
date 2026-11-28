package com.daka.service;

import com.daka.domain.AppUser;
import com.daka.domain.Binding;
import com.daka.domain.DailyReport;
import com.daka.domain.DakaItem;
import com.daka.repo.AppUserRepository;
import com.daka.repo.BindingRepository;
import com.daka.repo.DailyReportRepository;
import com.daka.repo.DakaItemRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);

    private final BindingRepository bindingRepo;
    private final DakaItemRepository itemRepo;
    private final DailyReportRepository reportRepo;
    private final CheckService checkService;
    private final ObjectMapper objectMapper;

    public ReportService(BindingRepository bindingRepo, DakaItemRepository itemRepo,
                         DailyReportRepository reportRepo, CheckService checkService,
                         ObjectMapper objectMapper) {
        this.bindingRepo = bindingRepo;
        this.itemRepo = itemRepo;
        this.reportRepo = reportRepo;
        this.checkService = checkService;
        this.objectMapper = objectMapper;
    }

    /** 为所有 ACTIVE 绑定生成指定日期的日报（幂等，可重复跑） */
    @Transactional
    public int generateForDate(LocalDate date) {
        List<Binding> actives = bindingRepo.findAll().stream()
                .filter(b -> b.getStatus() == Binding.Status.ACTIVE)
                .toList();
        int count = 0;
        for (Binding b : actives) {
            if (generateOne(b, date)) {
                count++;
            }
        }
        log.info("日报结算完成 date={} 生成 {} 份", date, count);
        return count;
    }

    @Transactional
    public boolean generateOne(Binding b, LocalDate date) {
        List<DakaItem> items = itemRepo.findByOwnerOpenidAndEnabledTrueOrderByIdAsc(b.getCheckerOpenid());
        List<Map<String, Object>> details = new ArrayList<>();
        int expected = 0, checked = 0, missed = 0, madeUp = 0;
        for (DakaItem item : items) {
            if (!ItemService.dueOn(item, date)) {
                continue;
            }
            expected++;
            boolean did = checkService.hasChecked(item.getId(), date);
            boolean fix = checkService.hasMadeUp(item.getId(), date);
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("itemId", item.getId());
            d.put("itemName", item.getName());
            d.put("checked", did);
            d.put("madeUp", fix);
            details.add(d);
            if (did) {
                checked++;
            } else {
                missed++;
                if (fix) {
                    madeUp++;
                }
            }
        }
        if (expected == 0) {
            return false;
        }
        DailyReport report = reportRepo.findByCheckerOpenidAndReportDate(b.getCheckerOpenid(), date)
                .orElseGet(DailyReport::new);
        report.setCheckerOpenid(b.getCheckerOpenid());
        report.setSupervisorOpenid(b.getSupervisorOpenid());
        report.setReportDate(date);
        report.setExpectedCount(expected);
        report.setCheckedCount(checked);
        report.setMissedCount(missed);
        report.setMissedMadeUpCount(madeUp);
        try {
            report.setDetailJson(objectMapper.writeValueAsString(details));
        } catch (JsonProcessingException e) {
            report.setDetailJson("[]");
        }
        reportRepo.save(report);
        return true;
    }

    public List<DailyReport> listForSupervisor(String supervisorOpenid) {
        return reportRepo.findBySupervisorOpenidOrderByReportDateDesc(supervisorOpenid);
    }

    public List<DailyReport> listForChecker(String checkerOpenid) {
        return reportRepo.findByCheckerOpenidOrderByReportDateDesc(checkerOpenid);
    }
}
