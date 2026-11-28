package com.daka.dto;

import java.util.List;

/** 统计相关响应体 */
public class StatsDtos {

    /** 单个打卡项的统计 */
    public record ItemStat(
            Long itemId,
            String itemName,
            int expectedDays,      // 统计区间内应打卡天数
            int checkedDays,       // 正式打卡天数
            int missedDays,        // 漏卡天数
            int missedMadeUpDays,  // 漏了但已补
            int missedOpenDays     // 漏了且没补
    ) {
    }

    /** 汇总统计 */
    public record StatsVO(
            String startDate,
            String endDate,
            int expectedDays,
            int checkedDays,
            int missedDays,
            int missedMadeUpDays,
            int missedOpenDays,
            List<ItemStat> items
    ) {
    }
}
