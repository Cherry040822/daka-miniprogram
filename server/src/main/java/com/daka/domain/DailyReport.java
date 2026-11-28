package com.daka.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 每日日报。每天结算一次，记录某个打卡者当日每个打卡项的完成情况，
 * 供监管者在小程序内查看。detailJson 保存逐项明细，便于前端直接渲染。
 */
@Entity
@Table(name = "daily_report",
        indexes = @Index(name = "idx_report_checker_date", columnList = "checker_openid,report_date"),
        uniqueConstraints = @UniqueConstraint(name = "uk_report_checker_date", columnNames = {"checker_openid", "report_date"}))
@Getter
@Setter
public class DailyReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "checker_openid", nullable = false, length = 64)
    private String checkerOpenid;

    @Column(name = "supervisor_openid", length = 64)
    private String supervisorOpenid;

    @Column(name = "report_date", nullable = false)
    private LocalDate reportDate;

    /** 当日应打卡项数 */
    @Column(name = "expected_count", nullable = false)
    private Integer expectedCount = 0;

    /** 已正式打卡数 */
    @Column(name = "checked_count", nullable = false)
    private Integer checkedCount = 0;

    /** 漏卡数（当天该打没打） */
    @Column(name = "missed_count", nullable = false)
    private Integer missedCount = 0;

    /** 漏卡中已补卡数 */
    @Column(name = "missed_made_up_count", nullable = false)
    private Integer missedMadeUpCount = 0;

    /** 逐项明细 JSON */
    @Lob
    @Column(name = "detail_json", columnDefinition = "TEXT")
    private String detailJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
