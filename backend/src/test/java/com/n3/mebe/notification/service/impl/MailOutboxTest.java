package com.n3.mebe.notification.service.impl;

import com.n3.mebe.notification.api.MailMessage;
import com.n3.mebe.notification.entity.OutboxMail;
import com.n3.mebe.notification.entity.OutboxStatus;
import com.n3.mebe.notification.repository.IOutboxMailRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:outbox;MODE=MSSQLServer;DATABASE_TO_UPPER=false",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "mail.outbox.interval=PT1H"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({MailService.class, MailOutboxDispatcher.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MailOutboxTest {

    @Autowired MailService mailService;
    @Autowired MailOutboxDispatcher dispatcher;
    @Autowired IOutboxMailRepository outbox;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoBean MailTransport sender;
    @MockitoBean Clock clock;

    private Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void setUp() {
        outbox.deleteAll();
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(clock.instant()).thenAnswer(i -> now);
        when(sender.render(any())).thenReturn("<p>Xin chào</p>");
    }

    @Test
    void enqueue_sendsNothingYet_thenDispatcherSendsOnce() {
        mailService.enqueue(message());
        verify(sender, never()).send(any(), any(), any());

        dispatcher.sendDue();
        dispatcher.sendDue();

        verify(sender, times(1)).send("a@b.vn", "Chào", "<p>Xin chào</p>");
        assertThat(only().getStatus()).isEqualTo(OutboxStatus.SENT);
    }

    @Test
    void businessRollsBack_mailDisappears() {
        new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
            mailService.enqueue(message());
            s.setRollbackOnly();
        });

        assertThat(outbox.count()).isZero();
    }

    @Test
    void smtpDown_retriesLater_andRecovers() {
        doThrow(new MailSendException("smtp chết")).when(sender).send(any(), any(), any());
        mailService.enqueue(message());

        dispatcher.sendDue();
        dispatcher.sendDue(); // chưa tới giờ thử lại
        verify(sender, times(1)).send(any(), any(), any());
        assertThat(only().getLastError()).contains("smtp chết");

        doNothing().when(sender).send(any(), any(), any());
        now = now.plus(Duration.ofMinutes(1));
        dispatcher.sendDue();
        assertThat(only().getStatus()).isEqualTo(OutboxStatus.SENT);
    }

    @Test
    void alwaysFailing_givesUp() {
        doThrow(new MailSendException("sai địa chỉ")).when(sender).send(any(), any(), any());
        mailService.enqueue(message());

        for (int i = 0; i < 10; i++) {
            dispatcher.sendDue();
            now = now.plus(Duration.ofDays(1));
        }

        assertThat(only().getStatus()).isEqualTo(OutboxStatus.FAILED);
        verify(sender, times(MailOutboxDispatcher.RETRY_AFTER.size() + 1)).send(any(), any(), any());
    }

    @Test
    void twoInstances_onlyOneClaims() {
        mailService.enqueue(message());
        long id = only().getMailId();
        var t = only().getNextAttemptAt();

        assertThat(outbox.claim(id, OutboxStatus.PENDING, t, t.plusMinutes(5))).isEqualTo(1);
        assertThat(outbox.claim(id, OutboxStatus.PENDING, t, t.plusMinutes(5))).isZero();
        // instance kia chết: hết 5 phút thì tới lượt gửi lại
        assertThat(outbox.claim(id, OutboxStatus.PENDING, t.plusMinutes(5), t.plusMinutes(10))).isEqualTo(1);
    }

    @Test
    void oldSentMails_areDeleted_pendingOnesStay() {
        mailService.enqueue(message());
        dispatcher.sendDue();
        mailService.enqueue(message());
        now = now.plus(Duration.ofDays(31));

        dispatcher.deleteOldMails();

        assertThat(only().getStatus()).isEqualTo(OutboxStatus.PENDING);
    }

    private OutboxMail only() {
        return outbox.findAll().get(0);
    }

    private static MailMessage message() {
        return new MailMessage("a@b.vn", "Chào", "createUserSuccess", Map.of());
    }
}
