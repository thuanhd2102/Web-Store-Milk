package com.n3.mebe.iam.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Gán role cho user. Chỉ giữ user_id (không map sang entity User) để module iam
 * không phải sửa entity của module user.
 */
@Entity
@Table(name = "iam_user_role")
@Getter
@Setter
public class IamUserRole {

    @EmbeddedId
    private IamUserRoleId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("roleId")
    @JoinColumn(name = "role_id")
    private IamRole role;

    @Column(name = "assigned_at", nullable = false)
    private LocalDateTime assignedAt;

    @Column(name = "assigned_by")
    private Integer assignedBy;

    public static IamUserRole of(int userId, IamRole role, Integer assignedBy, LocalDateTime now) {
        IamUserRole link = new IamUserRole();
        link.setId(new IamUserRoleId(userId, role.getRoleId()));
        link.setRole(role);
        link.setAssignedBy(assignedBy);
        link.setAssignedAt(now);
        return link;
    }
}
