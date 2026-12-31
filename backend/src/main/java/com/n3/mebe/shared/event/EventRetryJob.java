package com.n3.mebe.shared.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.modulith.events.AbandonPolicy;
import org.springframework.modulith.events.CompletedEventPublications;
import org.springframework.modulith.events.EventPublication;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Chạy lại những event mà {@code @ApplicationModuleListener} xử lý lỗi. Event kẹt vì app tắt giữa chừng thì
 * Spring Modulith tự chuyển sang lỗi sau một lúc ({@code spring.modulith.events.staleness.*}), rồi cũng về đây.
 */
@Component
@RequiredArgsConstructor
public class EventRetryJob {

    private static final Duration KEEP_COMPLETED = Duration.ofDays(7);

    private final FailedEventPublications failedEvents;

    private final CompletedEventPublications completedEvents;

    private final Clock clock;

    /** Chờ trước lần chạy lại đầu tiên, mỗi lần sau chờ gấp đôi. */
    @Value("${events.retry.first-delay}")
    private final Duration firstDelay;

    /** Có khoá để hai instance không cùng chạy lại một event. */
    @Scheduled(initialDelayString = "${events.retry.interval}", fixedDelayString = "${events.retry.interval}")
    @SchedulerLock(name = "event-retry", lockAtMostFor = "PT5M")
    public void retryFailed() {
        Instant now = clock.instant();
        failedEvents.resubmit(ResubmissionOptions.defaults().withFilter(event -> !nextAttemptAt(event).isAfter(now)));
    }

    /** Event đã bỏ cuộc (ABANDONED) thì giữ lại để còn xem và sửa tay. */
    @Scheduled(cron = "0 15 3 * * ?", zone = "Asia/Ho_Chi_Minh")
    @SchedulerLock(name = "event-cleanup", lockAtLeastFor = "PT1M")
    public void deleteOldEvents() {
        completedEvents.deletePublicationsOlderThan(KEEP_COMPLETED);
    }

    private Instant nextAttemptAt(EventPublication event) {
        Instant last = event.getLastResubmissionDate() != null ? event.getLastResubmissionDate() : event.getPublicationDate();
        return last.plus(firstDelay.multipliedBy(1L << (event.getCompletionAttempts() - 1)));
    }

    /** Lỗi mãi không hết thì thôi, để không chạy lại vô tận. */
    @Slf4j
    @Component
    static class GiveUpPolicy implements AbandonPolicy {

        /** Với lần chờ đầu 1 phút, 10 lần trải ra khoảng 8 tiếng rưỡi. */
        static final int MAX_ATTEMPTS = 10;

        @Override
        public Decision shouldAbandon(EventPublication event) {
            if (event.getCompletionAttempts() < MAX_ATTEMPTS) return Decision.DEFAULT;
            log.error("Bỏ event {} sau {} lần xử lý lỗi: {}", event.getIdentifier(), event.getCompletionAttempts(), event.getEvent());
            return Decision.ABANDON;
        }
    }
}
