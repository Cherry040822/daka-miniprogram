package com.daka.service;

import com.daka.common.BizException;
import com.daka.domain.DakaItem;
import com.daka.domain.DakaRecord;
import com.daka.dto.StatsDtos;
import com.daka.repo.DakaItemRepository;
import com.daka.repo.DakaRecordRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class StatsService {

    private final DakaItemRepository itemRepo;
    private final DakaRecordRepository recordRepo;

    public StatsService(DakaItemRepository itemRepo, DakaRecordRepository recordRepo) {
        this.itemRepo = itemRepo;
        this.recordRepo = recordRepo;
    }

    /**
     * 统计区间内每个打卡项的：应打卡天数、已打卡、漏卡、漏了已补、漏了未补。
     * 只统计有历史打卡项（含已停用），停用后不再产生新的应打卡日。
     */
    public StatsDtos.StatsVO stats(String ownerOpenid, LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            end = LocalDate.now();
            start = end.minusDays(29);
        }
        if (start.isAfter(end)) {
            throw new BizException("开始日期不能晚于结束日期");
        }
        if (ChronoUnit.DAYS.between(start, end) > 366) {
            throw new BizException("统计区间最长一年");
        }
        LocalDate today = LocalDate.now();
        LocalDate effectiveEnd = end.isAfter(today) ? today : end;

        List<DakaItem> items = itemRepo.findByOwnerOpenidOrderByIdAsc(ownerOpenid);
        List<DakaRecord> records = recordRepo.findByOwnerOpenidAndCheckDateBetweenOrderByIdAsc(ownerOpenid, start, effectiveEnd);
        Set<String> checkedKeys = records.stream()
                .filter(r -> r.getType() == DakaRecord.RecordType.CHECK)
                .map(r -> r.getItemId() + "#" + r.getCheckDate())
                .collect(Collectors.toCollection(HashSet::new));
        Set<String> makeupKeys = records.stream()
                .filter(r -> r.getType() == DakaRecord.RecordType.MAKEUP)
                .map(r -> r.getItemId() + "#" + r.getCheckDate())
                .collect(Collectors.toCollection(HashSet::new));

        List<StatsDtos.ItemStat> itemStats = new ArrayList<>();
        int sumExpected = 0, sumChecked = 0, sumMissed = 0, sumMadeUp = 0, sumOpen = 0;

        for (DakaItem item : items) {
            boolean hasRecord = records.stream().anyMatch(r -> r.getItemId().equals(item.getId()));
            if (!Boolean.TRUE.equals(item.getEnabled()) && !hasRecord) {
                continue; // 停用且区间内无记录的项不参与统计
            }
            int expected = 0, checked = 0, missed = 0, madeUp = 0, open = 0;
            for (LocalDate d = start; !d.isAfter(effectiveEnd); d = d.plusDays(1)) {
                if (!ItemService.dueOn(item, d)) {
                    continue;
                }
                expected++;
                String key = item.getId() + "#" + d;
                if (checkedKeys.contains(key)) {
                    checked++;
                    continue;
                }
                missed++;
                if (makeupKeys.contains(key)) {
                    madeUp++;
                } else {
                    open++;
                }
            }
            itemStats.add(new StatsDtos.ItemStat(item.getId(), item.getName(), expected, checked, missed, madeUp, open));
            sumExpected += expected;
            sumChecked += checked;
            sumMissed += missed;
            sumMadeUp += madeUp;
            sumOpen += open;
        }

        return new StatsDtos.StatsVO(start.toString(), effectiveEnd.toString(),
                sumExpected, sumChecked, sumMissed, sumMadeUp, sumOpen, itemStats);
    }
}
