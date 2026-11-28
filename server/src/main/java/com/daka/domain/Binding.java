package com.daka.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 绑定关系。一个打卡者与一个监管者两两绑定。
 * 由一方发起，另一方确认后 status = ACTIVE。
 */
@Entity
@Table(name = "binding",
        indexes = @Index(name = "idx_binding_checker", columnList = "checker_openid"),
        uniqueConstraints = @UniqueConstraint(name = "uk_binding_pair", columnNames = {"checker_openid", "supervisor_openid"}))
@Getter
@Setter
public class Binding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "checker_openid", nullable = false, length = 64)
    private String checkerOpenid;

    @Column(name = "supervisor_openid", nullable = false, length = 64)
    private String supervisorOpenid;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.PENDING;

    /** 发起绑定的那一方 openid，用于对方确认 */
    @Column(name = "initiator_openid", nullable = false, length = 64)
    private String initiatorOpenid;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public enum Status {
        PENDING, ACTIVE, REJECTED
    }
}
