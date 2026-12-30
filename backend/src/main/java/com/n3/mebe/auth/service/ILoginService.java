package com.n3.mebe.auth.service;

import com.n3.mebe.auth.dto.AuthSession;

public interface ILoginService {

    /**
     * Kiểm tra mật khẩu rồi phát JWT (ngắn hạn) và refresh token.
     *
     * @throws com.n3.mebe.shared.exception.AppException LOGIN_FAILED (sai tên hoặc mật khẩu) hoặc BAN_ACCOUNT
     */
    AuthSession login(String username, String password);

    /**
     * Đổi refresh token lấy JWT mới và refresh token mới.
     *
     * @throws com.n3.mebe.shared.exception.AppException SESSION_EXPIRED: phải đăng nhập lại
     */
    AuthSession refresh(String refreshToken);

    void logout(String refreshToken);
}
