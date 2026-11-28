package com.daka.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public class Dtos {

    /** 登录/注册。云托管会把 openid 放在请求头，前端也可以显式传 body 里的 openid 便于本地调试 */
    public record LoginReq(String openid, String nickname, String role) {
    }

    public record UserInfo(Long id, String openid, String nickname, String role,
                           String bindStatus, String partnerNickname, String partnerOpenid) {
    }

    public record ItemReq(@NotBlank @Size(max = 32) String name,
                          @Pattern(regexp = "DAILY|WEEKLY") String scheduleType,
                          List<Integer> weekdays,
                          String coverImage,
                          Boolean imageRequired,
                          String windowStart,
                          String windowEnd) {
    }

    public record ItemVO(Long id, String name, String scheduleType, List<Integer> weekdays, boolean enabled,
                         String coverImage, boolean imageRequired, String windowStart, String windowEnd) {
    }

    public record CheckReq(Long itemId, String note, String image) {
    }

    public record MakeupReq(Long itemId, @NotBlank String date, String note, String image) {
    }

    public record RecordVO(Long id, Long itemId, String itemName, String checkDate,
                           String type, String note, String image, String createdAt) {
    }

    public record BindReq(String partnerOpenid) {
    }

    public record BindConfirmReq(Long bindingId, boolean accept) {
    }

    public record BindingVO(Long id, String checkerOpenid, String supervisorOpenid,
                            String status, String initiatorOpenid,
                            String checkerNickname, String supervisorNickname) {
    }

    /** 日历某一天：状态 + 当天相关记录数 */
    public record CalendarDay(String date, String status, int dueCount, int checkedCount,
                              int missedCount, int missedMadeUpCount) {
    }
}
