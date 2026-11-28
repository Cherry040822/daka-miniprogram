package com.daka.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 打卡记录。只创建不更新，打卡时间由服务端生成，不接受前端传入。
 * type = CHECK 正式打卡；type = MAKEUP 补卡。
 * checkDate 表示这条记录归属的业务日期（补卡时是补的那一天，不是当前时间）。
 */
@Entity
@Table(name = "daka_record",
        indexes = {
                @Index(name = "idx_record_owner_date", columnList = "owner_openid,check_date"),
                @Index(name = "idx_record_item_date", columnList = "item_id,check_date")
        },
        uniqueConstraints = @UniqueConstraint(name = "uk_record_item_date_type",
                columnNames = {"item_id", "check_date", "type"}))
@Getter
@Setter
public class DakaRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "owner_openid", nullable = false, length = 64)
    private String ownerOpenid;

    @Column(name = "check_date", nullable = false)
    private LocalDate checkDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RecordType type;

    @Column(length = 200)
    private String note;

    /** 打卡照片，base64，可空 */
    @Lob
    @Column(name = "image")
    private String image;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public enum RecordType {
        CHECK, MAKEUP
    }
}
