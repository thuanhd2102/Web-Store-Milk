package com.n3.mebe.notification.service.impl;

import com.n3.mebe.notification.dto.MailMessage;
import com.n3.mebe.notification.entity.OutboxMail;
import com.n3.mebe.notification.repository.IOutboxMailRepository;
import com.n3.mebe.notification.service.IMailService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailService implements IMailService {

    private final MailTransport sender;

    private final IOutboxMailRepository outbox;

    private final Clock clock;

    @Override
    public void send(MailMessage message) {
        try {
            sender.send(message.to(), message.subject(), sender.render(message));
        } catch (MailException e) {
            log.error("Không gửi được mail (mẫu {})", message.template(), e);
            throw new AppException(ErrorCode.MAIL_SEND_FAILED);
        }
    }

    // Cố ý không có @Transactional: dựng mail lỗi thì người gọi bắt được mà transaction của họ không bị đánh dấu rollback
    @Override
    public void enqueue(MailMessage message) {
        if (!StringUtils.hasText(message.to())) {
            log.warn("Bỏ qua mail mẫu {}: không có địa chỉ nhận", message.template());
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        OutboxMail mail = new OutboxMail();
        mail.setRecipient(message.to());
        mail.setSubject(message.subject());
        mail.setBody(sender.render(message));
        mail.setCreatedAt(now);
        mail.setNextAttemptAt(now);
        outbox.save(mail);
    }
}
