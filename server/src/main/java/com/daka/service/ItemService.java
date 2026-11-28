package com.daka.service;

import com.daka.common.BizException;
import com.daka.domain.DakaItem;
import com.daka.repo.DakaItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ItemService {

    private final DakaItemRepository itemRepo;

    public ItemService(DakaItemRepository itemRepo) {
        this.itemRepo = itemRepo;
    }

    public List<DakaItem> list(String ownerOpenid) {
        return itemRepo.findByOwnerOpenidAndEnabledTrueOrderByIdAsc(ownerOpenid);
    }

    @Transactional
    public DakaItem create(String ownerOpenid, String name, String scheduleType, List<Integer> weekdays) {
        DakaItem item = new DakaItem();
        item.setOwnerOpenid(ownerOpenid);
        item.setName(name.trim());
        applySchedule(item, scheduleType, weekdays);
        return itemRepo.save(item);
    }

    @Transactional
    public DakaItem update(String ownerOpenid, Long id, String name, String scheduleType, List<Integer> weekdays) {
        DakaItem item = itemRepo.findByIdAndOwnerOpenid(id, ownerOpenid)
                .orElseThrow(() -> new BizException("打卡项不存在"));
        if (name != null && !name.isBlank()) {
            item.setName(name.trim());
        }
        if (scheduleType != null) {
            applySchedule(item, scheduleType, weekdays);
        }
        return itemRepo.save(item);
    }

    @Transactional
    public void disable(String ownerOpenid, Long id) {
        DakaItem item = itemRepo.findByIdAndOwnerOpenid(id, ownerOpenid)
                .orElseThrow(() -> new BizException("打卡项不存在"));
        item.setEnabled(false);
        itemRepo.save(item);
    }

    private void applySchedule(DakaItem item, String scheduleType, List<Integer> weekdays) {
        DakaItem.ScheduleType type = "WEEKLY".equals(scheduleType)
                ? DakaItem.ScheduleType.WEEKLY : DakaItem.ScheduleType.DAILY;
        item.setScheduleType(type);
        if (type == DakaItem.ScheduleType.DAILY) {
            item.setWeekdays(null);
        } else {
            if (weekdays == null || weekdays.isEmpty()) {
                throw new BizException("按星期打卡需要至少选择一天");
            }
            List<Integer> sorted = weekdays.stream().distinct().sorted().collect(Collectors.toList());
            if (sorted.stream().anyMatch(d -> d < 1 || d > 7)) {
                throw new BizException("星期范围是 1~7（周一到周日）");
            }
            item.setWeekdays(sorted.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
    }

    public static List<Integer> parseWeekdays(String weekdays) {
        if (weekdays == null || weekdays.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(weekdays.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::valueOf)
                .collect(Collectors.toList());
    }

    /** 该打卡项在指定日期是否应打卡 */
    public static boolean dueOn(DakaItem item, java.time.LocalDate date) {
        if (!Boolean.TRUE.equals(item.getEnabled())) {
            return false;
        }
        if (item.getScheduleType() == DakaItem.ScheduleType.DAILY) {
            return true;
        }
        return parseWeekdays(item.getWeekdays()).contains(date.getDayOfWeek().getValue());
    }
}
