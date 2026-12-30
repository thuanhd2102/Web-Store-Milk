package com.n3.mebe.auth.service;

import com.n3.mebe.user.service.IPasswordService;
import com.n3.mebe.user.service.IPasswordService.TemporaryPassword;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ForgotPasswordService {

    private final IPasswordService passwordService;

    private final AccountMailer mailer;

    /** Gửi mail trong transaction: mail lỗi thì rollback, khách vẫn đăng nhập được bằng mật khẩu cũ. */
    @Transactional
    public void sendTemporaryPassword(String email) {
        TemporaryPassword temporary = passwordService.issueTemporary(email);
        mailer.sendTemporaryPassword(temporary.user(), temporary.raw());
    }
}
