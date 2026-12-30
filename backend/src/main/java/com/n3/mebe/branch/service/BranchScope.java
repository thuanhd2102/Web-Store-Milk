package com.n3.mebe.branch.service;

import com.n3.mebe.branch.repository.IStaffBranchRepository;
import com.n3.mebe.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Người đang đăng nhập được làm việc với cửa hàng nào. Kho tổng (không thuộc cửa hàng) cần quyền mọi kho. */
@Component
@RequiredArgsConstructor
public class BranchScope {

    public static final String ALL = "inventory:scope:all";

    private final IStaffBranchRepository staffBranchRepository;

    public boolean isAll() {
        return CurrentUser.hasAuthority(ALL);
    }

    /** Các cửa hàng được gán. Chỉ có nghĩa khi {@link #isAll()} là false. */
    public Set<Integer> branchIds() {
        return CurrentUser.id().map(staffBranchRepository::findBranchIdsOf).orElse(Set.of());
    }

    public boolean covers(Integer branchId) {
        return isAll() || (branchId != null && branchIds().contains(branchId));
    }
}
