package com.n3.mebe.branch;

import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/** Quyền của module branch. */
@Component
public class BranchPermissions implements PermissionProvider {

    public static final String BRANCH_MANAGE = "branch:manage";

    @Override
    public String module() {
        return "branch";
    }

    @Override
    public String moduleName() {
        return "Cửa hàng";
    }

    @Override
    public List<PermissionDefinition> permissions() {
        return List.of(PermissionDefinition.of(BRANCH_MANAGE, "Quản lý cửa hàng",
                "Thêm, sửa cửa hàng và gán nhân viên vào cửa hàng"));
    }
}
