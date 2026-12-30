package com.n3.mebe.iam.dto;

import java.util.List;

/** Danh sách role mới của user (thay toàn bộ). */
public record UserRolesRequest(List<Integer> roleIds) {
}
