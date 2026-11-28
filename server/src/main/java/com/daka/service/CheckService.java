package com.daka.service;

import com.daka.common.BizException;
import com.daka.domain.DakaItem;
import com.daka.domain.DakaRecord;
import com.daka.repo.DakaItemRepository;
import com.daka.repo.DakaRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class CheckService {

    private final DakaItemRepository itemRepo;
    private final DakaRecordRepository recordRepo;

    public CheckService(DakaItemRepository itemRepo, DakaRecordRepository recordRepo) {
        this.itemRepo = itemRepo;
        this.recordRepo = recordRepo;
    }

    /** 正式打卡。只能打今天，时间由服务端生成。 */
    @Transactional
    public DakaRecord check(String ownerOpenid, Long itemId, String note, String image) {
        DakaItem item = itemRepo.findByIdAndOwnerOpenid(itemId, ownerOpenid)
                .orElseThrow(() -> new BizException("打卡项不存在"));
        if (!Boolean.TRUE.equals(item.getEnabled())) {
            throw new BizException("该打卡项已停用");
        }
        // 时间窗校验：当前时间必须在允许打卡的区间内
        java.time.LocalTime now = java.time.LocalTime.now();
        if (!ItemService.inWindow(item, now)) {
            throw new BizException(String.format("该打卡项可打卡时间为 %s - %s，现在不在时间范围内",
                    ItemService.fmtTime(item.getWindowStart()), ItemService.fmtTime(item.getWindowEnd())));
        }
        if (Boolean.TRUE.equals(item.getImageRequired()) && (image == null || image.isBlank())) {
            throw new BizException("该打卡项需要上传图片");
        }
        LocalDate today = LocalDate.now();
        if (recordRepo.existsByItemIdAndCheckDateAndType(itemId, today, DakaRecord.RecordType.CHECK)) {
            throw new BizException("今天已经打过卡了");
        }
        DakaRecord r = new DakaRecord();
        r.setItemId(itemId);
        r.setOwnerOpenid(ownerOpenid);
        r.setCheckDate(today);
        r.setType(DakaRecord.RecordType.CHECK);
        r.setNote(trimNote(note));
        r.setImage(image);
        return recordRepo.save(r);
    }

    /**
     * 补卡。补的是过去某一天，打卡日期记为被补的那天，但 created_at 记录真实操作时间。
     * 补卡不会被当作正式打卡计入，只在统计里标注"漏了但已补"。
     */
    @Transactional
    public DakaRecord makeup(String ownerOpenid, Long itemId, LocalDate date, String note, String image) {
        DakaItem item = itemRepo.findByIdAndOwnerOpenid(itemId, ownerOpenid)
                .orElseThrow(() -> new BizException("打卡项不存在"));
        LocalDate today = LocalDate.now();
        if (date == null) {
            throw new BizException("请选择要补卡的日期");
        }
        if (date.isAfter(today)) {
            throw new BizException("不能给未来日期补卡");
        }
        if (date.isEqual(today)) {
            throw new BizException("今天请直接打卡，不支持补卡");
        }
        if (!ItemService.dueOn(item, date)) {
            throw new BizException("该日期这个打卡项本来就无需打卡");
        }
        if (Boolean.TRUE.equals(item.getImageRequired()) && (image == null || image.isBlank())) {
            throw new BizException("该打卡项需要上传图片");
        }
        if (recordRepo.existsByItemIdAndCheckDateAndType(itemId, date, DakaRecord.RecordType.CHECK)) {
            throw new BizException("该日期已有正式打卡，无需补卡");
        }
        if (recordRepo.existsByItemIdAndCheckDateAndType(itemId, date, DakaRecord.RecordType.MAKEUP)) {
            throw new BizException("该日期已经补过卡了");
        }
        DakaRecord r = new DakaRecord();
        r.setItemId(itemId);
        r.setOwnerOpenid(ownerOpenid);
        r.setCheckDate(date);
        r.setType(DakaRecord.RecordType.MAKEUP);
        r.setNote(trimNote(note));
        r.setImage(image);
        return recordRepo.save(r);
    }

    public List<DakaRecord> today(String ownerOpenid) {
        return recordRepo.findByOwnerOpenidAndCheckDateOrderByIdAsc(ownerOpenid, LocalDate.now());
    }

    public List<DakaRecord> byDate(String ownerOpenid, LocalDate date) {
        return recordRepo.findByOwnerOpenidAndCheckDateOrderByIdAsc(ownerOpenid, date);
    }

    public List<DakaRecord> between(String ownerOpenid, LocalDate start, LocalDate end) {
        return recordRepo.findByOwnerOpenidAndCheckDateBetweenOrderByIdAsc(ownerOpenid, start, end);
    }

    private String trimNote(String note) {
        if (note == null) {
            return null;
        }
        String t = note.trim();
        if (t.isEmpty()) {
            return null;
        }
        return t.length() > 200 ? t.substring(0, 200) : t;
    }

    /** 用于日报生成：判断某天是否已正式打卡/已补卡 */
    public boolean hasChecked(Long itemId, LocalDate date) {
        return recordRepo.existsByItemIdAndCheckDateAndType(itemId, date, DakaRecord.RecordType.CHECK);
    }

    public boolean hasMadeUp(Long itemId, LocalDate date) {
        return recordRepo.existsByItemIdAndCheckDateAndType(itemId, date, DakaRecord.RecordType.MAKEUP);
    }

    public LocalDateTime now() {
        return LocalDateTime.now();
    }

    /** 月历：每天应打卡数、已打卡数、漏卡数、漏了已补数，并给出汇总状态 */
    public List<com.daka.dto.Dtos.CalendarDay> calendar(String ownerOpenid, LocalDate monthFirst) {
        List<DakaItem> items = itemRepo.findByOwnerOpenidOrderByIdAsc(ownerOpenid);
        LocalDate today = LocalDate.now();
        LocalDate start = monthFirst.withDayOfMonth(1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());
        LocalDate effectiveEnd = end.isAfter(today) ? today : end;
        List<DakaRecord> records = recordRepo.findByOwnerOpenidAndCheckDateBetweenOrderByIdAsc(ownerOpenid, start, effectiveEnd);
        java.util.Set<String> checked = new java.util.HashSet<>();
        java.util.Set<String> makeup = new java.util.HashSet<>();
        for (DakaRecord r : records) {
            String key = r.getItemId() + "#" + r.getCheckDate();
            if (r.getType() == DakaRecord.RecordType.CHECK) {
                checked.add(key);
            } else {
                makeup.add(key);
            }
        }
        List<com.daka.dto.Dtos.CalendarDay> result = new java.util.ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            if (d.isAfter(today)) {
                result.add(new com.daka.dto.Dtos.CalendarDay(d.toString(), "FUTURE", 0, 0, 0, 0));
                continue;
            }
            int due = 0, done = 0, missed = 0, madeUp = 0;
            for (DakaItem item : items) {
                if (!ItemService.dueOn(item, d)) {
                    continue;
                }
                due++;
                String key = item.getId() + "#" + d;
                if (checked.contains(key)) {
                    done++;
                } else {
                    missed++;
                    if (makeup.contains(key)) {
                        madeUp++;
                    }
                }
            }
            String status;
            if (due == 0) {
                status = "NONE";
            } else if (done == due) {
                status = "DONE";
            } else if (missed == madeUp) {
                status = "MADE_UP";
            } else if (done > 0) {
                status = "PARTIAL";
            } else {
                status = "MISSED";
            }
            result.add(new com.daka.dto.Dtos.CalendarDay(d.toString(), status, due, done, missed, madeUp));
        }
        return result;
    }
}
