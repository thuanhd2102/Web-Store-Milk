package com.n3.mebe.notification.service;

import com.n3.mebe.notification.dto.MailMessage;

public interface IMailService {

    /** @throws com.n3.mebe.shared.exception.AppException MAIL_SEND_FAILED nếu không gửi được */
    void send(MailMessage message);
}
