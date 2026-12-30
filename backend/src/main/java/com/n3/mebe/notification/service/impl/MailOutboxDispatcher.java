package com.n3.mebe.notification.service.impl;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import com.n3.mebe.notification.entity.OutboxMail;
import com.n3.mebe.notification.entity.OutboxStatus;
import com.n3.mebe.notification.repository.IOutboxMailRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Gửi mail trong hộp thư đi. Không mở transaction trong lúc nói chuyện với SMTP, để kết nối DB không bị giữ khi Gmail chậm.
 * Bảo đảm "ít nhất một lần": app chết đúng lúc vừa gửi xong thì khách có thể nhận hai mail, nhưng không bao giờ mất mail.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class MailOutboxDispatcher {

    /** Chờ trước lần thử kế tiếp. Hết danh sách này mà vẫn lỗi thì bỏ cuộc. */
    static final List<Duration> RETRY_AFTER = List.of(
            Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(3));

    private static final int BATCH_SIZE = 20;
    private static final Duration LEASE = Duration.ofMinutes(5);
    private static final Duration KEEP_SENT = Duration.ofDays(30);

    private final IOutboxMailRepository outbox;

    private final MailTransport sender;

    private final Clock clock;

    /** Không cần @SchedulerLock: từng mail đã có claim(), nên nhiều instance chia nhau gửi được. */
    @Scheduled(initialDelayString = "${mail.outbox.interval}", fixedDelayString = "${mail.outbox.interval}")
    public void sendDue() {
        for (long id : outbox.findDue(OutboxStatus.PENDING, now(), Limit.of(BATCH_SIZE))) {
            LocalDateTime now = now();
            if (outbox.claim(id, OutboxStatus.PENDING, now, now.plus(LEASE)) == 1) {
                outbox.findById(id).ifPresent(this::deliver);
            }
        }
    }

    /** Nội dung mail có tên, địa chỉ của khách nên không giữ mãi. */
    @Scheduled(cron = "0 30 3 * * ?", zone = "Asia/Ho_Chi_Minh")
    @SchedulerLock(name = "mail-outbox-cleanup", lockAtLeastFor = "PT1M")
    public void deleteOldMails() {
        outbox.deleteOlderThan(OutboxStatus.SENT, now().minus(KEEP_SENT));
    }

    private void deliver(OutboxMail mail) {
        try {
            sender.send(mail.getRecipient(), mail.getSubject(), mail.getBody());
            mail.setStatus(OutboxStatus.SENT);
            mail.setSentAt(now());
            mail.setLastError(null);
        } catch (RuntimeException e) {
            mail.setLastError(shorten(e.getMessage()));
            if (mail.getAttempts() > RETRY_AFTER.size()) {
                mail.setStatus(OutboxStatus.FAILED);
                log.error("Bỏ mail {} sau {} lần gửi lỗi", mail.getMailId(), mail.getAttempts(), e);
            } else {
                mail.setNextAttemptAt(now().plus(RETRY_AFTER.get(mail.getAttempts() - 1)));
                log.warn("Gửi mail {} lỗi lần {}, thử lại lúc {}", mail.getMailId(), mail.getAttempts(), mail.getNextAttemptAt());
            }
        }
        outbox.save(mail);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static String shorten(String message) {
        return message == null || message.length() <= 500 ? message : message.substring(0, 500);
    }
}
