package com.n3.mebe.auth.listener;

import com.n3.mebe.auth.service.RefreshTokenService;
import com.n3.mebe.user.event.PasswordChangedEvent;
import com.n3.mebe.user.event.UserAccessChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Đổi mật khẩu hoặc khoá tài khoản thì mọi thiết bị phải đăng nhập lại. Chạy cùng transaction với thay đổi. */
@Component
@RequiredArgsConstructor
public class SessionRevokeListener {

    private final RefreshTokenService refreshTokens;

    @EventListener
    public void on(PasswordChangedEvent event) {
        refreshTokens.revokeAllOfUser(event.userId());
    }

    @EventListener
    public void on(UserAccessChangedEvent event) {
        if (event.change() == UserAccessChangedEvent.Change.STATUS_CHANGED) {
            refreshTokens.revokeAllOfUser(event.userId());
        }
    }
}
