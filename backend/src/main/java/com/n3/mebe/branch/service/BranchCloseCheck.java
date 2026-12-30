package com.n3.mebe.branch.service;

/** Module khác chặn việc ngừng cửa hàng khi còn việc dở dang (vd. còn kho hoạt động): ném AppException. */
public interface BranchCloseCheck {

    void requireCanClose(int branchId);
}
