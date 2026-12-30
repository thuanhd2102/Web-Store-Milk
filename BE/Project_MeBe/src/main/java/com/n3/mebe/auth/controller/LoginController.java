package com.n3.mebe.auth.controller;

import com.n3.mebe.auth.dto.AuthSession;
import com.n3.mebe.auth.dto.LoginResponse;
import com.n3.mebe.auth.service.ILoginService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.web.RateLimit;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class LoginController {

    static final String SESSION_PATH = "/api/v1/auth";

    private final ILoginService loginService;

    private final RefreshCookie cookie;

    @RateLimit(name = "login", max = 10)
    @PostMapping({SESSION_PATH + "/login", "/login"})
    LoginResponse signin(@RequestParam String username, @RequestParam String password, HttpServletResponse response) {
        return start(loginService.login(username, password), response);
    }

    /** FE gọi khi JWT hết hạn. */
    @RateLimit(name = "refresh", max = 60)
    @PostMapping(SESSION_PATH + "/refresh")
    LoginResponse refresh(@CookieValue(name = RefreshCookie.NAME, required = false) String token, HttpServletResponse response) {
        try {
            if (!StringUtils.hasText(token)) throw new AppException(ErrorCode.SESSION_EXPIRED);
            return start(loginService.refresh(token), response);
        } catch (AppException e) {
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.cleared());
            throw e;
        }
    }

    @PostMapping(SESSION_PATH + "/logout")
    String logout(@CookieValue(name = RefreshCookie.NAME, required = false) String token, HttpServletResponse response) {
        if (StringUtils.hasText(token)) loginService.logout(token);
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.cleared());
        return "Đã đăng xuất";
    }

    private LoginResponse start(AuthSession session, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.of(session.refreshToken(), session.refreshMaxAge()));
        return session.response();
    }
}
