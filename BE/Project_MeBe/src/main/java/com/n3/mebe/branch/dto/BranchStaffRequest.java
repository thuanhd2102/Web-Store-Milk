package com.n3.mebe.branch.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record BranchStaffRequest(@NotNull(message = "Vui lòng chọn nhân viên") List<@NotNull Integer> userIds) {
}
