package com.n3.mebe.persistence;

import com.n3.mebe.iam.IamPermissions;
import com.n3.mebe.iam.entity.IamPermission;
import com.n3.mebe.iam.entity.IamRole;
import com.n3.mebe.iam.entity.IamUserRole;
import com.n3.mebe.iam.repository.IIamPermissionRepository;
import com.n3.mebe.iam.repository.IIamRoleRepository;
import com.n3.mebe.iam.repository.IIamUserRoleRepository;
import com.n3.mebe.iam.service.IamAuthorityService;
import com.n3.mebe.iam.service.PermissionCatalog;
import com.n3.mebe.iam.service.PermissionSyncService;
import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** JPQL của module iam và đồng bộ quyền, chạy trên H2 chế độ SQL Server (không cần Docker). */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:mebe_iam;MODE=MSSQLServer;DATABASE_TO_UPPER=false",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class IamPersistenceTest {

    @Autowired TestEntityManager em;
    @Autowired IIamPermissionRepository permissionRepository;
    @Autowired IIamRoleRepository roleRepository;
    @Autowired IIamUserRoleRepository userRoleRepository;

    private User user(String name, UserStatus status) {
        User u = new User();
        u.setUsername(name);
        u.setEmail(name + "@example.test");
        u.setStatus(status);
        return em.persist(u);
    }

    private IamPermission permission(String code, boolean active) {
        IamPermission p = new IamPermission();
        p.setCode(code);
        p.setModule("t");
        p.setModuleName("T");
        p.setName(code);
        p.setActive(active);
        p.setSyncedAt(LocalDateTime.now());
        return em.persist(p);
    }

    private IamRole role(String code, boolean superAdmin, IamPermission... permissions) {
        IamRole r = new IamRole();
        r.setCode(code);
        r.setName(code);
        r.setSuperAdmin(superAdmin);
        r.setCreatedAt(LocalDateTime.now());
        r.getPermissions().addAll(List.of(permissions));
        return em.persist(r);
    }

    private void assign(User u, IamRole r) {
        em.persist(IamUserRole.of(u.getUserId(), r, null, LocalDateTime.now()));
    }

    @Test
    void permissionCodes_unionOfRoles_onlyActive() {
        var a = permission("t:a", true);
        var b = permission("t:b", true);
        var old = permission("t:old", false);
        User u = user("u1", UserStatus.ACTIVE);
        assign(u, role("R1", false, a, old));
        assign(u, role("R2", false, a, b));
        em.flush();
        em.clear();

        assertThat(userRoleRepository.findPermissionCodesByUserId(u.getUserId())).containsExactlyInAnyOrder("t:a", "t:b");
        assertThat(userRoleRepository.findByUserId(u.getUserId())).hasSize(2)
                .allSatisfy(l -> assertThat(l.getRole().getCode()).startsWith("R"));
    }

    @Test
    void countActiveSuperAdminsExcept_ignoresBannedAndExcluded() {
        IamRole sa = role("SA", true);
        User a = user("a", UserStatus.ACTIVE);
        User b = user("b", UserStatus.BANNED);
        User c = user("c", UserStatus.ACTIVE);
        assign(a, sa);
        assign(b, sa);
        em.flush();

        assertThat(userRoleRepository.countActiveSuperAdminsExcept(a.getUserId(), UserStatus.BANNED)).isZero();
        assign(c, sa);
        em.flush();
        assertThat(userRoleRepository.countActiveSuperAdminsExcept(a.getUserId(), UserStatus.BANNED)).isEqualTo(1);
    }

    @Test
    void sync_addsNew_updatesChanged_deactivatesRemoved() {
        permission("iam:role:read", true).setName("tên cũ");
        permission("iam:removed:x", true);
        em.flush();

        PermissionProvider extra = new PermissionProvider() {
            public String module() { return "report"; }
            public String moduleName() { return "Báo cáo"; }
            public List<PermissionDefinition> permissions() {
                return List.of(PermissionDefinition.of("report:view", "Xem báo cáo", "Mới thêm"));
            }
        };
        var catalog = new PermissionCatalog(List.of(new IamPermissions(), extra));
        var authority = new IamAuthorityService(null, userRoleRepository, catalog, new ConcurrentMapCacheManager());
        var sync = new PermissionSyncService(catalog, permissionRepository, authority, Clock.systemUTC());

        var result = sync.sync();

        assertThat(result.added()).isEqualTo(4);        // 3 quyền iam còn lại + report:view
        assertThat(result.updated()).isEqualTo(1);      // iam:role:read đổi tên
        assertThat(result.deactivated()).isEqualTo(1);  // iam:removed:x
        assertThat(permissionRepository.findById("report:view").orElseThrow().getModuleName()).isEqualTo("Báo cáo");
        assertThat(permissionRepository.findById("iam:removed:x").orElseThrow().isActive()).isFalse();
        assertThat(permissionRepository.findAllByActiveTrueOrderByModuleAscSortOrderAsc())
                .extracting(IamPermission::getCode)
                .doesNotContain("iam:removed:x").contains("report:view", "iam:role:read");

        // Chạy lại không đổi gì
        assertThat(sync.sync()).isEqualTo(new PermissionSyncService.SyncResult(0, 0, 0));
        assertThat(Set.copyOf(catalog.codes())).hasSize(5);
    }
}
