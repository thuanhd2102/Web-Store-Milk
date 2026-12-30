package com.n3.mebe.branch.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** Nhân viên thuộc cửa hàng nào. Chỉ giữ user_id, không map sang entity User. */
@Entity
@Table(name = "staff_branch")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class StaffBranch {

    @EmbeddedId
    private Key id;

    @Embeddable
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {

        @Column(name = "user_id")
        private Integer userId;

        @Column(name = "branch_id")
        private Integer branchId;
    }
}
