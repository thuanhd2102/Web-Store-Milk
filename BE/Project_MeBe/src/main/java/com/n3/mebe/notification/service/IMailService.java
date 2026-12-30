package com.n3.mebe.notification.service;

import com.n3.mebe.notification.dto.MailMessage;

public interface IMailService {

    /**
     * Gửi ngay và chờ kết quả. Dùng cho mail mà khách đang ngồi đợi, hoặc chứa OTP / mật khẩu nên không được lưu lại.
     *
     * @throws com.n3.mebe.shared.exception.AppException MAIL_SEND_FAILED nếu không gửi được
     */
    void send(MailMessage message);

    /**
     * Ghi vào hộp thư đi, gửi nền sau vài giây và tự thử lại khi lỗi. Nằm trong transaction của người gọi:
     * nghiệp vụ rollback thì không có mail, nghiệp vụ commit thì mail không thể mất.
     */
    void enqueue(MailMessage message);
}
