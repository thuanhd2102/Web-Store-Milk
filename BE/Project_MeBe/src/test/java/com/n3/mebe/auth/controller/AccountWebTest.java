package com.n3.mebe.auth.controller;

import com.n3.mebe.auth.security.CustomFilterSecurity;
import com.n3.mebe.auth.security.CustomUserDetailService;
import com.n3.mebe.auth.security.JwtUtilHelper;
import com.n3.mebe.auth.service.ILoginService;
import com.n3.mebe.auth.service.impl.OtpService;
import com.n3.mebe.notification.service.ISendMailService;
import com.n3.mebe.shared.security.AccessGuard;
import com.n3.mebe.shared.security.AuthorityResolver;
import com.n3.mebe.user.controller.UserController;
import com.n3.mebe.user.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Định dạng response mà FE dựa vào khi đăng nhập / đăng ký. */
@WebMvcTest(controllers = {LoginController.class, UserController.class})
@Import({CustomFilterSecurity.class, JwtUtilHelper.class, AccessGuard.class})
@TestPropertySource(properties = "jwt.privateKey=dGVzdC1rZXktdGVzdC1rZXktdGVzdC1rZXktdGVzdC1rZXk=")
class AccountWebTest {

    @Autowired MockMvc mvc;

    @MockitoBean ILoginService loginService;
    @MockitoBean IUserService userService;
    @MockitoBean ISendMailService mailService;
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
        when(loginService.checkLogin("a", "b")).thenReturn(true);
        when(loginService.getUserId("a")).thenReturn(1);
        when(loginService.getUserRole("a")).thenReturn("admin");

        mvc.perform(post("/login").param("username", "a").param("password", "b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.role").value("admin"));
    }

    @Test
    void wrongPassword_is401WithMessage() throws Exception {
        mvc.perform(post("/login").param("username", "a").param("password", "sai"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void signup_succeedsEvenIfWelcomeMailFails() throws Exception {
        when(userService.createUser(any())).thenReturn(true);
        when(mailService.sendMailCreateSuccess(any())).thenThrow(new MailSendException("smtp"));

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
        verify(userService, never()).createUser(any());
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
        verify(mailService, never()).sendOtpCheckEmailExist(any());
    }
}
