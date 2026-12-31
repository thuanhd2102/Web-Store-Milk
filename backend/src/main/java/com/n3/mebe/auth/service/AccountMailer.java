package com.n3.mebe.auth.service;

import com.n3.mebe.user.api.UserInfo;
import com.n3.mebe.notification.api.MailMessage;
import com.n3.mebe.notification.api.MailApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Các mail về tài khoản. */
@Component
@RequiredArgsConstructor
public class AccountMailer {

    private final MailApi mailService;

    public void queueWelcome(UserInfo user) {
        mailService.enqueue(new MailMessage(user.email(), "CHÚC MỪNG BẠN ĐÃ TẠO TÀI KHOẢN THÀNH CÔNG",
                "createUserSuccess", Map.of("firstName", text(user.firstName()), "lastName", text(user.lastName()))));
    }

    // Hai mail dưới chứa bí mật và khách đang chờ: gửi thẳng, không lưu vào hộp thư đi

    public void sendTemporaryPassword(UserInfo user, String password) {
        mailService.send(new MailMessage(user.email(), "XÁC NHẬN TẠO MỚI THÔNG TIN NGƯỜI DÙNG", "client",
                Map.of("firstName", text(user.firstName()), "lastName", text(user.lastName()),
                        "username", text(user.username()), "password", password)));
    }

    public void sendOtp(String email, String otp) {
        mailService.send(new MailMessage(email, otp + " LÀ MÃ XÁC MINH EMAIL CỦA BẠN", "sendOTP", Map.of("OTP", otp)));
    }

    /** Tài khoản cũ có thể thiếu tên; Map.of không nhận null. */
    private static String text(String value) {
        return value == null ? "" : value;
    }
}
