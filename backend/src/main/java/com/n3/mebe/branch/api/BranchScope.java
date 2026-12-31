package com.n3.mebe.branch.api;

import java.util.Set;

/** Người đang đăng nhập được làm việc với cửa hàng nào. Kho tổng (không thuộc cửa hàng) cần quyền mọi kho. */
public interface BranchScope {

    String ALL = "inventory:scope:all";

    boolean isAll();

    /** Các cửa hàng được gán. Chỉ có nghĩa khi {@link #isAll()} là false. */
    Set<Integer> branchIds();

    boolean covers(Integer branchId);
}
