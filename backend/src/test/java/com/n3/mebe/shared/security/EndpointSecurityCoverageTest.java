package com.n3.mebe.shared.security;

import com.n3.mebe.iam.service.PermissionCatalog;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lưới an toàn cho "dễ mở rộng": thêm endpoint/quyền mới mà quên khai báo thì test đỏ ngay.
 * <ul>
 *   <li>Mọi chuỗi quyền trong {@code @PreAuthorize} phải được khai báo trong một {@link PermissionProvider}
 *       (gõ sai tên quyền = endpoint không ai gọi được).</li>
 *   <li>Mọi endpoint ghi dữ liệu (POST/PUT/PATCH/DELETE) phải có {@code @PreAuthorize}, trừ danh sách công khai.</li>
 * </ul>
 */
class EndpointSecurityCoverageTest {

    private static final String BASE_PACKAGE = "com.n3.mebe";
    private static final Pattern PERMISSION_LITERAL = Pattern.compile("'([a-z][a-z0-9-]*(?::[a-z][a-z0-9-]*)+)'");

    /** Endpoint ghi dữ liệu được phép không có @PreAuthorize (khớp CustomFilterSecurity.PUBLIC_*). */
    private static final Set<String> PUBLIC_WRITE_ENDPOINTS = Set.of(
            "LoginController#signin",
            "LoginController#refresh", // xác thực bằng cookie refresh token
            "LoginController#logout",
            "ForgotPasswordController#createSendEmail",
            "AccountController#register",
            "AccountController#registerGuest",
            "AccountController#sendOtp",
            "AccountController#checkOtp");

    private static PermissionCatalog catalog;
    private static List<Method> handlers;

    @BeforeAll
    static void scan() throws Exception {
        var providerScanner = new ClassPathScanningCandidateComponentProvider(false);
        providerScanner.addIncludeFilter(new AssignableTypeFilter(PermissionProvider.class));
        List<PermissionProvider> providers = new ArrayList<>();
        for (var bd : providerScanner.findCandidateComponents(BASE_PACKAGE)) {
            providers.add((PermissionProvider) Class.forName(bd.getBeanClassName()).getDeclaredConstructor().newInstance());
        }
        catalog = new PermissionCatalog(providers);

        var controllerScanner = new ClassPathScanningCandidateComponentProvider(false);
        controllerScanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));
        handlers = new ArrayList<>();
        for (var bd : controllerScanner.findCandidateComponents(BASE_PACKAGE)) {
            for (Method m : Class.forName(bd.getBeanClassName()).getDeclaredMethods()) {
                if (AnnotatedElementUtils.hasAnnotation(m, RequestMapping.class)) handlers.add(m);
            }
        }
    }

    @Test
    void scanFoundControllersAndPermissions() {
        assertThat(handlers).hasSizeGreaterThan(50);
        assertThat(catalog.codes()).contains("product:create", "order:read:own", "iam:role:manage");
    }

    @Test
    void everyPermissionInPreAuthorize_isDeclared() {
        List<String> problems = new ArrayList<>();
        for (Method m : handlers) {
            PreAuthorize pre = preAuthorizeOf(m);
            if (pre == null) continue;
            Matcher matcher = PERMISSION_LITERAL.matcher(pre.value());
            while (matcher.find()) {
                String p = matcher.group(1);
                // @access.can('order:read', ...) dùng tiền tố: cần có order:read:own hoặc order:read:all
                boolean known = catalog.contains(p) || catalog.contains(p + ":own") || catalog.contains(p + ":all");
                if (!known) problems.add(name(m) + " -> '" + p + "'");
            }
        }
        assertThat(problems).as("Quyền dùng trong @PreAuthorize nhưng chưa khai báo trong *Permissions").isEmpty();
    }

    @Test
    void everyWriteEndpoint_hasPreAuthorize_unlessPublic() {
        List<String> missing = new ArrayList<>();
        for (Method m : handlers) {
            RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(m, RequestMapping.class);
            boolean write = mapping != null && Arrays.stream(mapping.method()).anyMatch(rm ->
                    rm == RequestMethod.POST || rm == RequestMethod.PUT || rm == RequestMethod.PATCH
                            || rm == RequestMethod.DELETE);
            if (write && preAuthorizeOf(m) == null && !PUBLIC_WRITE_ENDPOINTS.contains(name(m))) {
                missing.add(name(m));
            }
        }
        assertThat(missing).as("Endpoint ghi dữ liệu chưa gắn @PreAuthorize").isEmpty();
    }

    private static PreAuthorize preAuthorizeOf(Method m) {
        PreAuthorize pre = AnnotatedElementUtils.findMergedAnnotation(m, PreAuthorize.class);
        return pre != null ? pre : AnnotatedElementUtils.findMergedAnnotation(m.getDeclaringClass(), PreAuthorize.class);
    }

    private static String name(Method m) {
        return m.getDeclaringClass().getSimpleName() + "#" + m.getName();
    }
}
