package com.n3.mebe.branch.dto;

import java.util.List;

public record BranchResponse(int branchId, String code, String name, String address, String phone, boolean active,
                             Long version, List<StaffResponse> staff) {
}
