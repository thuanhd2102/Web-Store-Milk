package com.n3.mebe.notification.service.impl;

import com.n3.mebe.notification.dto.MailMessage;
import com.n3.mebe.notification.service.IMailService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

@Slf4j
@Service
@RequiredArgsConstructor
public class MailService implements IMailService {

    private final JavaMailSender mailSender;

    private final SpringTemplateEngine templateEngine;

    @Override
    public void send(MailMessage message) {
        Context context = new Context();
        context.setVariables(message.props());
        String html = templateEngine.process(message.template(), context);
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "utf-8");
            helper.setTo(message.to());
            helper.setSubject(message.subject());
            helper.setText(html, true);
            mailSender.send(mime);
        } catch (MessagingException | MailException e) {
            log.error("Không gửi được mail (mẫu {})", message.template(), e);
            throw new AppException(ErrorCode.MAIL_SEND_FAILED);
        }
    }
}
