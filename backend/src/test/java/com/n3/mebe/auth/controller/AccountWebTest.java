package com.n3.mebe.auth.controller;

import com.n3.mebe.user.api.UserRole;
import com.n3.mebe.user.api.UserStatus;
import com.n3.mebe.user.api.UserInfo;
import com.n3.mebe.user.api.UserApi;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.allOf;
import java.time.Duration;
import jakarta.servlet.http.Cookie;
import com.n3.mebe.auth.dto.AuthSession;
import com.n3.mebe.auth.security.CustomFilterSecurity;
import com.n3.mebe.auth.security.CustomUserDetailService;
import com.n3.mebe.auth.security.JwtUtilHelper;
import com.n3.mebe.auth.dto.LoginResponse;
import com.n3.mebe.auth.service.AccountMailer;
import com.n3.mebe.auth.service.GuestAccountService;
import com.n3.mebe.auth.service.ILoginService;
import com.n3.mebe.auth.service.impl.OtpService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.security.AccessGuard;
import com.n3.mebe.shared.security.AuthorityResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Định dạng response mà FE dựa vào khi đăng nhập / đăng ký. */
@WebMvcTest(controllers = {LoginController.class, AccountController.class})
@Import({CustomFilterSecurity.class, RefreshCookie.class, JwtUtilHelper.class, AccessGuard.class})
@TestPropertySource(properties = "jwt.privateKey=dGVzdC1rZXktdGVzdC1rZXktdGVzdC1rZXktdGVzdC1rZXk=")
class AccountWebTest {

    @Autowired MockMvc mvc;

    @MockitoBean ILoginService loginService;
    @MockitoBean UserApi userApi;
    @MockitoBean GuestAccountService guestAccountService;
    @MockitoBean AccountMailer mailer;
    @MockitoBean OtpService otpService;
    @MockitoBean AuthorityResolver authorityResolver;
    @MockitoBean CustomUserDetailService userDetailService;
    @MockitoBean StringRedisTemplate redis;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        when(redis.opsForValue()).thenReturn(mock(ValueOperations.class));
    }

    @Test
    void login_returnsTokenAndRole() throws Exception {
        when(loginService.login("a", "b")).thenReturn(session("refresh-1"));

        mvc.perform(post("/login").param("username", "a").param("password", "b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.role").value("admin"))
                // Refresh token chỉ nằm trong cookie mà JavaScript không đọc được
                .andExpect(content().string(not(containsString("refresh-1"))))
                .andExpect(header().string("Set-Cookie", allOf(containsString("mebe_refresh=refresh-1"),
                        containsString("HttpOnly"), containsString("SameSite=Lax"), containsString("Path=/api/v1/auth"))));
    }

    @Test
    void refresh_rotatesCookie_andFailureClearsIt() throws Exception {
        when(loginService.refresh("cu")).thenReturn(session("moi"));
        when(loginService.refresh("sai")).thenThrow(new AppException(ErrorCode.SESSION_EXPIRED));

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("mebe_refresh", "cu")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.token").value("jwt"))
                .andExpect(cookie().value("mebe_refresh", "moi"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("mebe_refresh", "sai")))
                .andExpect(status().isUnauthorized()).andExpect(cookie().maxAge("mebe_refresh", 0));
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void logout_revokesAndClearsCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("mebe_refresh", "cu")))
                .andExpect(status().isOk()).andExpect(cookie().maxAge("mebe_refresh", 0));
        verify(loginService).logout("cu");
    }

    private static AuthSession session(String refreshToken) {
        return new AuthSession(new LoginResponse("jwt", "admin"), refreshToken, Duration.ofDays(30));
    }

    @Test
    void wrongPassword_is401WithMessage() throws Exception {
        when(loginService.login("a", "sai")).thenThrow(new AppException(ErrorCode.LOGIN_FAILED));
        mvc.perform(post("/login").param("username", "a").param("password", "sai"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void signup_succeedsEvenIfWelcomeMailFails() throws Exception {
        when(userApi.register(any())).thenReturn(new UserInfo(5, "u", "u@mail.com", "A", "B", null, UserRole.MEMBER, UserStatus.ACTIVE));
        doThrow(new AppException(ErrorCode.MAIL_SEND_FAILED)).when(mailer).queueWelcome(any());

        mvc.perform(post("/user/signup").contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"An","lastName":"Trần","username":"an","email":"a@b.vn","password":"123456",
                         "birthOfDate":"02/01/2000","phoneNumber":"0901234567"}"""))
                .andExpect(status().isOk());
    }

    @Test
    void signup_withBadData_reportsEachField_andCreatesNothing() throws Exception {
        mvc.perform(post("/user/signup").contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":" ","lastName":"Trần","username":"an","email":"sai","password":"123",
                         "birthOfDate":"02/01/2999","phoneNumber":"09x"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.email").value("Email không hợp lệ"))
                .andExpect(jsonPath("$.data.password").value("Mật khẩu phải có 6-72 ký tự"))
                .andExpect(jsonPath("$.data.firstName").exists())
                .andExpect(jsonPath("$.data.birthOfDate").exists())
                .andExpect(jsonPath("$.data.phoneNumber").exists())
                .andExpect(jsonPath("$.data.lastName").doesNotExist());
        verify(userApi, never()).register(any());
    }

    @Test
    void badOrMissingRequestParam_is400_notServerError() throws Exception {
        mvc.perform(post("/user/send_otp_mail").param("email", "sai"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email không hợp lệ"))
                .andExpect(jsonPath("$.data.email").value("Email không hợp lệ"));
        mvc.perform(post("/user/send_otp_mail"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dữ liệu gửi lên không hợp lệ"));
        verify(guestAccountService, never()).sendOtp(any());
    }
}
