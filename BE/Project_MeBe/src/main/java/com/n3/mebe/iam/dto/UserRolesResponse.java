package com.n3.mebe.iam.dto;

import java.util.List;

public record UserRolesResponse(int userId, List<RoleSummary> roles) {

    public record RoleSummary(Integer roleId, String code, String name) {
    }
}
