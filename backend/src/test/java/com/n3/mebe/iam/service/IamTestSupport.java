package com.n3.mebe.iam.service;

import com.n3.mebe.iam.entity.IamPermission;
import com.n3.mebe.iam.entity.IamRole;
import com.n3.mebe.shared.security.AuthenticatedUser;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.LinkedHashSet;

final class IamTestSupport {

    private IamTestSupport() {
    }

    static void loginAs(int userId, String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(userId, "user" + userId), null,
                Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList()));
    }

    static IamPermission permission(String code) {
        IamPermission p = new IamPermission();
        p.setCode(code);
        p.setModule(code.substring(0, code.indexOf(':')));
        p.setModuleName(p.getModule());
        p.setName(code);
        p.setActive(true);
        return p;
    }

    static IamRole role(int id, String code, boolean system, boolean superAdmin, String... permissions) {
        IamRole r = new IamRole();
        r.setRoleId(id);
        r.setCode(code);
        r.setName(code);
        r.setSystem(system);
        r.setSuperAdmin(superAdmin);
        r.setVersion(0L);
        r.setPermissions(new LinkedHashSet<>(Arrays.stream(permissions).map(IamTestSupport::permission).toList()));
        return r;
    }
}
