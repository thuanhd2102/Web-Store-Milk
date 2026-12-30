package com.n3.mebe.auth.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Cookie giữ refresh token. HttpOnly: JavaScript (kể cả mã độc chèn vào trang) không đọc được.
 * SameSite=Lax: trang web khác không gửi POST kèm cookie này được, nên không cần CSRF token.
 * Path: trình duyệt chỉ gửi nó cho các API phiên đăng nhập.
 */
@Component
class RefreshCookie {

    static final String NAME = "mebe_refresh";

    private final boolean secure;

    RefreshCookie(@Value("${app.cookie-secure:false}") boolean secure) {
        this.secure = secure;
    }

    String of(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value).httpOnly(true).secure(secure).sameSite("Lax")
                .path(LoginController.SESSION_PATH).maxAge(maxAge).build().toString();
    }

    String cleared() {
        return of("", Duration.ZERO);
    }
}
