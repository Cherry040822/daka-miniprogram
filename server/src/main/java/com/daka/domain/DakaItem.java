package com.daka.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 打卡项。一个打卡者可以建多个打卡项。
 * 生效规则：scheduleType = DAILY 每天都该打；WEEKLY 只在 weekdays 指定的星期几该打。
 * weekdays 用 1~7 表示周一到周日，逗号分隔，如 "1,3,5"。
 * windowStart/windowEnd 为可打卡时间窗口，均为 null 表示不限时间。
 * imageRequired 为 true 时，打卡必须上传图片。
 */
@Entity
@Table(name = "daka_item", indexes = @Index(name = "idx_item_owner", columnList = "owner_openid"))
@Getter
@Setter
public class DakaItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_openid", nullable = false, length = 64)
    private String ownerOpenid;

    @Column(nullable = false, length = 32)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "schedule_type", nullable = false, length = 16)
    private ScheduleType scheduleType = ScheduleType.DAILY;

    @Column(length = 32)
    private String weekdays;

    /** 打卡项配图，base64，可空 */
    @Lob
    @Column(name = "cover_image")
    private String coverImage;

    /** 打卡时图片是否必填 */
    @Column(name = "image_required")
    private Boolean imageRequired = false;

    /** 可打卡开始时间，null 表示不限 */
    @Column(name = "window_start")
    private LocalTime windowStart;

    /** 可打卡结束时间，null 表示不限 */
    @Column(name = "window_end")
    private LocalTime windowEnd;

    @Column(nullable = false)
    private Boolean enabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public enum ScheduleType {
        DAILY, WEEKLY
    }
}
