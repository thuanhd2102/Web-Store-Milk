package com.n3.mebe.notification.repository;

import com.n3.mebe.notification.entity.OutboxMail;
import com.n3.mebe.notification.entity.OutboxStatus;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface IOutboxMailRepository extends JpaRepository<OutboxMail, Long> {

    @Query("SELECT m.mailId FROM OutboxMail m WHERE m.status = :status AND m.nextAttemptAt <= :now ORDER BY m.nextAttemptAt, m.mailId")
    List<Long> findDue(@Param("status") OutboxStatus status, @Param("now") LocalDateTime now, Limit limit);

    /**
     * Giữ chỗ một mail tới {@code until}. Nhiều instance cùng quét thì chỉ một bên nhận được 1, bên kia nhận 0.
     * Instance chết giữa chừng thì hết {@code until} mail lại tới lượt gửi.
     */
    @Transactional
    @Modifying
    @Query("UPDATE OutboxMail m SET m.attempts = m.attempts + 1, m.nextAttemptAt = :until "
            + "WHERE m.mailId = :id AND m.status = :pending AND m.nextAttemptAt <= :now")
    int claim(@Param("id") long id, @Param("pending") OutboxStatus pending,
              @Param("now") LocalDateTime now, @Param("until") LocalDateTime until);

    @Transactional
    @Modifying
    @Query("DELETE FROM OutboxMail m WHERE m.status = :status AND m.sentAt < :before")
    int deleteOlderThan(@Param("status") OutboxStatus status, @Param("before") LocalDateTime before);
}
