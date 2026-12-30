package com.n3.mebe.iam.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Nhật ký mọi thay đổi phân quyền: ai, làm gì, trên đối tượng nào, lúc nào. */
@Entity
@Table(name = "iam_audit")
@Getter
@Setter
public class IamAudit {

    public static final int MAX_DETAIL = 4000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long auditId;

    /** null = hệ thống (đồng bộ lúc khởi động, đăng ký tài khoản...). */
    @Column(name = "actor_user_id")
    private Integer actorUserId;

    @Column(name = "action", nullable = false, length = 40)
    private String action;

    @Column(name = "target_type", nullable = false, length = 20)
    private String targetType;

    @Column(name = "target_id", nullable = false, length = 50)
    private String targetId;

    /** Cột DB là NVARCHAR(MAX); giới hạn 4000 ký tự ở tầng ứng dụng (xem IamAuditService). */
    @Column(name = "detail", length = IamAudit.MAX_DETAIL)
    private String detail;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
