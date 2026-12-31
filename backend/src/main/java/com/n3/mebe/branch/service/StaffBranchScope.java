package com.n3.mebe.branch.service;

import com.n3.mebe.branch.api.BranchScope;
import com.n3.mebe.branch.repository.IStaffBranchRepository;
import com.n3.mebe.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class StaffBranchScope implements BranchScope {

    private final IStaffBranchRepository staffBranchRepository;

    @Override
    public boolean isAll() {
        return CurrentUser.hasAuthority(ALL);
    }

    @Override
    public Set<Integer> branchIds() {
        return CurrentUser.id().map(staffBranchRepository::findBranchIdsOf).orElse(Set.of());
    }

    @Override
    public boolean covers(Integer branchId) {
        return isAll() || (branchId != null && branchIds().contains(branchId));
    }
}
