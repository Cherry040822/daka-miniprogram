package com.daka.service;

import com.daka.common.BizException;
import com.daka.domain.DakaItem;
import com.daka.repo.DakaItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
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
    public DakaItem create(String ownerOpenid, DakaItem draft) {
        draft.setOwnerOpenid(ownerOpenid);
        draft.setEnabled(true);
        draft.setId(null);
        return itemRepo.save(draft);
    }

    @Transactional
    public DakaItem update(String ownerOpenid, Long id, DakaItem patch) {
        DakaItem item = itemRepo.findByIdAndOwnerOpenid(id, ownerOpenid)
                .orElseThrow(() -> new BizException("打卡项不存在"));
        if (patch.getName() != null && !patch.getName().isBlank()) {
            item.setName(patch.getName().trim());
        }
        if (patch.getScheduleType() != null) {
            item.setScheduleType(patch.getScheduleType());
            item.setWeekdays(patch.getWeekdays());
        }
        // 图片、必填、时间窗允许清空，所以直接覆盖
        item.setCoverImage(patch.getCoverImage());
        item.setImageRequired(patch.getImageRequired());
        item.setWindowStart(patch.getWindowStart());
        item.setWindowEnd(patch.getWindowEnd());
        return itemRepo.save(item);
    }

    @Transactional
    public void disable(String ownerOpenid, Long id) {
        DakaItem item = itemRepo.findByIdAndOwnerOpenid(id, ownerOpenid)
                .orElseThrow(() -> new BizException("打卡项不存在"));
        item.setEnabled(false);
        itemRepo.save(item);
    }

    /**
     * 把请求参数转成实体，并做校验。update=true 时只填非空字段（用于部分更新）。
     */
    public DakaItem fromRequest(String name, String scheduleType, List<Integer> weekdays,
                                String coverImage, Boolean imageRequired,
                                String windowStart, String windowEnd) {
        DakaItem item = new DakaItem();
        if (name != null) {
            if (name.isBlank()) {
                throw new BizException("请填写打卡项名称");
            }
            item.setName(name.trim());
        }
        if (scheduleType != null) {
            DakaItem.ScheduleType type = "WEEKLY".equals(scheduleType)
                    ? DakaItem.ScheduleType.WEEKLY : DakaItem.ScheduleType.DAILY;
            item.setScheduleType(type);
            if (type == DakaItem.ScheduleType.WEEKLY) {
                if (weekdays == null || weekdays.isEmpty()) {
                    throw new BizException("按星期打卡需要至少选择一天");
                }
                List<Integer> sorted = weekdays.stream().distinct().sorted().collect(Collectors.toList());
                if (sorted.stream().anyMatch(d -> d < 1 || d > 7)) {
                    throw new BizException("星期范围是 1~7（周一到周日）");
                }
                item.setWeekdays(sorted.stream().map(String::valueOf).collect(Collectors.joining(",")));
            } else {
                item.setWeekdays(null);
            }
        }
        item.setCoverImage(coverImage);
        item.setImageRequired(Boolean.TRUE.equals(imageRequired));
        LocalTime start = parseTime(windowStart, "开始时间");
        LocalTime end = parseTime(windowEnd, "结束时间");
        if (start != null && end != null && !start.isBefore(end)) {
            throw new BizException("结束时间必须晚于开始时间");
        }
        item.setWindowStart(start);
        item.setWindowEnd(end);
        return item;
    }

    private LocalTime parseTime(String s, String field) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(s.trim());
        } catch (Exception e) {
            throw new BizException(field + "格式应为 HH:mm");
        }
    }

    /** 当前时间是否在打卡时间窗内；未设置时间窗则任何时候都可打卡 */
    public static boolean inWindow(DakaItem item, LocalTime now) {
        LocalTime start = item.getWindowStart();
        LocalTime end = item.getWindowEnd();
        if (start == null || end == null) {
            return true;
        }
        return !now.isBefore(start) && !now.isAfter(end);
    }

    public static String fmtTime(LocalTime t) {
        return t == null ? null : t.toString();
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
