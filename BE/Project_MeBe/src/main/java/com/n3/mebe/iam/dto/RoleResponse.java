package com.n3.mebe.iam.dto;

import java.time.LocalDateTime;
import java.util.List;

public record RoleResponse(Integer roleId, String code, String name, String description, boolean system,
                           boolean superAdmin, List<String> permissions, long userCount,
                           LocalDateTime updatedAt, Long version) {
}
