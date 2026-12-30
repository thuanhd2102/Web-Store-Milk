package com.n3.mebe.iam.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Quyền do code khai báo, được đồng bộ vào DB lúc khởi động (xem PermissionSyncService). */
@Entity
@Table(name = "iam_permission")
@Getter
@Setter
public class IamPermission {

    @Id
    @Column(name = "code", length = 100)
    private String code;

    @Column(name = "module", nullable = false, length = 50)
    private String module;

    @Column(name = "module_name", nullable = false, length = 100)
    private String moduleName;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "scope", length = 10)
    private String scope;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** false khi quyền đã bị xoá khỏi code: giữ dòng để không mất lịch sử, nhưng không còn hiệu lực. */
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "synced_at", nullable = false)
    private LocalDateTime syncedAt;
}
