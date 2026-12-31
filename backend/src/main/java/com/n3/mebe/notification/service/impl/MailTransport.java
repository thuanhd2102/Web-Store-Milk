package com.n3.mebe.notification.service.impl;

import com.n3.mebe.notification.api.MailMessage;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

/** Dựng HTML và nói chuyện với SMTP. */
@Component
@RequiredArgsConstructor
class MailTransport {

    private final JavaMailSender smtp;

    private final SpringTemplateEngine templateEngine;

    String render(MailMessage message) {
        Context context = new Context();
        context.setVariables(message.props());
        return templateEngine.process(message.template(), context);
    }

    /** @throws org.springframework.mail.MailException nếu không gửi được */
    void send(String to, String subject, String html) {
        MimeMessage mime = smtp.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "utf-8");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
        } catch (MessagingException e) {
            throw new MailPreparationException(e);
        }
        smtp.send(mime);
    }
}
