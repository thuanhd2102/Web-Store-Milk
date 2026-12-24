package com.n3.mebe.iam.web;

import com.n3.mebe.auth.security.CustomFilterSecurity;
import com.n3.mebe.auth.security.CustomUserDetailService;
import com.n3.mebe.auth.security.JwtUtilHelper;
import com.n3.mebe.catalog.controller.ProductController;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.iam.controller.IamAdminController;
import com.n3.mebe.iam.controller.MeController;
import com.n3.mebe.iam.dto.MyPermissionsResponse;
import com.n3.mebe.iam.dto.RoleResponse;
import com.n3.mebe.iam.service.IamQueryService;
import com.n3.mebe.iam.service.RoleService;
import com.n3.mebe.iam.service.UserRoleService;
import com.n3.mebe.shared.security.AccessGuard;
import com.n3.mebe.shared.security.AuthorityResolver;
import com.n3.mebe.shared.security.ResolvedAccess;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm tra đầu-cuối tầng web: JWT thật → AuthorityResolver (mock) → URL rule → @PreAuthorize → 401/403/2xx.
 * Không cần DB/Redis. ProductController có method package-private: kiểm tra luôn @PreAuthorize vẫn chặn được.
 */
@WebMvcTest(controllers = {ProductController.class, IamAdminController.class, MeController.class})
@Import({com.n3.mebe.shared.validation.JsonPart.class, CustomFilterSecurity.class, JwtUtilHelper.class, AccessGuard.class})
@TestPropertySource(properties = "jwt.privateKey=dGVzdC1rZXktdGVzdC1rZXktdGVzdC1rZXktdGVzdC1rZXk=")
class SecurityWebTest {

    @Autowired MockMvc mvc;
    @Autowired JwtUtilHelper jwt;

    @MockitoBean AuthorityResolver authorityResolver;
    @MockitoBean CustomUserDetailService userDetailService;
    @MockitoBean IProductService productService;
    @MockitoBean RoleService roleService;
    @MockitoBean UserRoleService userRoleService;
    @MockitoBean IamQueryService queryService;
    @MockitoBean org.springframework.data.redis.core.StringRedisTemplate redis; // RateLimitInterceptor cần, test không dùng

    private String tokenFor(int userId, String... authorities) {
        when(authorityResolver.resolve(userId)).thenReturn(new ResolvedAccess(true, "user" + userId, Set.of(authorities)));
        return "Bearer " + jwt.generateToken("user" + userId, userId);
    }

    @Test
    void publicGet_needsNoLogin() throws Exception {
        when(productService.getListProduct()).thenReturn(List.of());
        mvc.perform(get("/product/list")).andExpect(status().isOk());
    }

    @Test
    void guestWrite_is401() throws Exception {
        mvc.perform(delete("/product/delete/product_id=1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        verify(productService, never()).deleteProduct(anyInt());
    }

    @Test
    void loggedInWithoutPermission_is403() throws Exception {
        mvc.perform(delete("/product/delete/product_id=1").header("Authorization", tokenFor(5, "ROLE_MEMBER", "order:read:own")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        verify(productService, never()).deleteProduct(anyInt());
    }

    @Test
    void withPermission_isAllowed() throws Exception {
        mvc.perform(delete("/product/delete/product_id=1").header("Authorization", tokenFor(6, "product:delete")))
                .andExpect(status().isOk());
        verify(productService).deleteProduct(1);
    }

    @Test
    void permissionChange_takesEffectWithoutNewToken() throws Exception {
        String token = tokenFor(7);
        mvc.perform(delete("/product/delete/product_id=2").header("Authorization", token)).andExpect(status().isForbidden());

        // Admin cấp quyền cho role của user 7 -> resolver trả quyền mới, token cũ dùng tiếp được
        when(authorityResolver.resolve(7)).thenReturn(new ResolvedAccess(true, "user7", Set.of("product:delete")));
        mvc.perform(delete("/product/delete/product_id=2").header("Authorization", token)).andExpect(status().isOk());
    }

    @Test
    void bannedUser_tokenNoLongerWorks() throws Exception {
        String token = tokenFor(8, "product:delete");
        when(authorityResolver.resolve(8)).thenReturn(ResolvedAccess.inactive());

        mvc.perform(delete("/product/delete/product_id=1").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void garbageToken_is401() throws Exception {
        mvc.perform(delete("/product/delete/product_id=1").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void iamWrite_needsManagePermission() throws Exception {
        String body = "{\"code\":\"KHO\",\"name\":\"Kho\",\"permissions\":[]}";
        mvc.perform(post("/api/v1/iam/roles").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("Authorization", tokenFor(9, "iam:role:read")))
                .andExpect(status().isForbidden());
        verify(roleService, never()).create(any());

        when(roleService.create(any())).thenReturn(new RoleResponse(10, "KHO", "Kho", null, false, false, List.of(), 0, null, 0L));
        mvc.perform(post("/api/v1/iam/roles").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("Authorization", tokenFor(10, "iam:role:manage")))
                .andExpect(status().isCreated());
    }

    @Test
    void mePermissions_forAnyLoggedInUser() throws Exception {
        when(queryService.me(any())).thenReturn(new MyPermissionsResponse(11, "user11", false, List.of("MEMBER"), List.of()));

        mvc.perform(get("/api/v1/me/permissions").header("Authorization", tokenFor(11, "ROLE_MEMBER")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/me/permissions")).andExpect(status().isUnauthorized());
    }
}
