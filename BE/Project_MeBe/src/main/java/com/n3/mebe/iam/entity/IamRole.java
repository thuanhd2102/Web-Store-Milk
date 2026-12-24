package com.n3.mebe.iam.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "iam_role")
@Getter
@Setter
public class IamRole {

    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final String STAFF = "STAFF";
    public static final String MEMBER = "MEMBER";
    public static final String GUEST = "GUEST";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "role_id")
    private Integer roleId;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description")
    private String description;

    /** Role hệ thống: không xoá, không đổi mã. */
    @Column(name = "is_system", nullable = false)
    private boolean system;

    /** Tự có mọi quyền (kể cả quyền thêm sau này); quyền của role này không sửa được. */
    @Column(name = "is_super_admin", nullable = false)
    private boolean superAdmin;

    @ManyToMany
    @JoinTable(name = "iam_role_permission",
            joinColumns = @JoinColumn(name = "role_id"),
            inverseJoinColumns = @JoinColumn(name = "permission_code"))
    private Set<IamPermission> permissions = new LinkedHashSet<>();

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "[version]")
    private Long version;
}
