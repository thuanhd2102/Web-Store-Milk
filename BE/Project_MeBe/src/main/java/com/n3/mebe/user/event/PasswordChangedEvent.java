package com.n3.mebe.user.event;

/** Mật khẩu vừa đổi (tự đổi, quên mật khẩu, hoặc admin đặt lại). Module auth nghe để thu hồi phiên đăng nhập. */
public record PasswordChangedEvent(int userId) {
}
