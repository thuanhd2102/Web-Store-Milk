package com.n3.mebe.auth.service;

import com.n3.mebe.auth.dto.LoginResponse;

public interface ILoginService {

    /**
     * Kiểm tra mật khẩu rồi phát JWT.
     *
     * @throws com.n3.mebe.shared.exception.AppException LOGIN_FAILED (sai tên hoặc mật khẩu) hoặc BAN_ACCOUNT
     */
    LoginResponse login(String username, String password);
}
