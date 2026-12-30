package com.n3.mebe.auth.service;

import com.n3.mebe.notification.dto.MailMessage;
import com.n3.mebe.notification.service.IMailService;
import com.n3.mebe.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Các mail về tài khoản. */
@Component
@RequiredArgsConstructor
public class AccountMailer {

    private final IMailService mailService;

    public void queueWelcome(User user) {
        mailService.enqueue(new MailMessage(user.getEmail(), "CHÚC MỪNG BẠN ĐÃ TẠO TÀI KHOẢN THÀNH CÔNG",
                "createUserSuccess", Map.of("firstName", text(user.getFirstName()), "lastName", text(user.getLastName()))));
    }

    // Hai mail dưới chứa bí mật và khách đang chờ: gửi thẳng, không lưu vào hộp thư đi

    public void sendTemporaryPassword(User user, String password) {
        mailService.send(new MailMessage(user.getEmail(), "XÁC NHẬN TẠO MỚI THÔNG TIN NGƯỜI DÙNG", "client",
                Map.of("firstName", text(user.getFirstName()), "lastName", text(user.getLastName()),
                        "username", text(user.getUsername()), "password", password)));
    }

    public void sendOtp(String email, String otp) {
        mailService.send(new MailMessage(email, otp + " LÀ MÃ XÁC MINH EMAIL CỦA BẠN", "sendOTP", Map.of("OTP", otp)));
    }

    /** Tài khoản cũ có thể thiếu tên; Map.of không nhận null. */
    private static String text(String value) {
        return value == null ? "" : value;
    }
}
