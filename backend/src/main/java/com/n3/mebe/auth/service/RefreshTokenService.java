package com.n3.mebe.auth.service;

import com.n3.mebe.auth.entity.RefreshToken;
import com.n3.mebe.auth.repository.IRefreshTokenRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Refresh token dùng một lần: mỗi lần đổi là nhận token mới, token cũ bỏ đi.
 * Token đã dùng mà bị gửi lại nghĩa là có hai người cùng giữ nó, nên cả phiên bị thu hồi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    /** Hai tab cùng đổi một lúc, hoặc mạng rớt sau khi server đã đổi: gửi lại trong khoảng này vẫn hợp lệ. */
    static final Duration REUSE_GRACE = Duration.ofSeconds(30);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final IRefreshTokenRepository repository;

    private final Clock clock;

    /** Tính từ lúc đăng nhập, đổi token không kéo dài thêm. */
    @Value("${jwt.refresh-ttl:P30D}")
    private Duration ttl = Duration.ofDays(30);

    /** @param raw token gốc, chỉ có ở đây và trong cookie của khách */
    public record IssuedToken(int userId, String raw, Duration maxAge) {
    }

    @Transactional
    public IssuedToken issue(int userId) {
        LocalDateTime now = now();
        return create(userId, UUID.randomUUID().toString(), now, now.plus(ttl));
    }

    /** @throws AppException SESSION_EXPIRED nếu token sai, hết hạn hoặc đã bị thu hồi */
    @Transactional(noRollbackFor = AppException.class) // thu hồi phiên rồi mới báo lỗi: không được rollback việc thu hồi
    public IssuedToken rotate(String raw) {
        LocalDateTime now = now();
        RefreshToken token = repository.findByTokenHash(hash(raw))
                .filter(t -> t.getRevokedAt() == null && t.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new AppException(ErrorCode.SESSION_EXPIRED));
        boolean firstUse = repository.markUsed(token.getTokenId(), now) == 1;
        // usedAt null mà markUsed trả 0: request khác vừa dùng token này cách đây vài mili giây
        if (!firstUse && token.getUsedAt() != null && token.getUsedAt().plus(REUSE_GRACE).isBefore(now)) {
            repository.revokeFamily(token.getFamilyId(), now);
            log.warn("Refresh token của user {} bị dùng lại, đã thu hồi phiên", token.getUserId());
            throw new AppException(ErrorCode.SESSION_EXPIRED);
        }
        return create(token.getUserId(), token.getFamilyId(), now, token.getExpiresAt());
    }

    /** Đăng xuất thiết bị này. Token lạ thì bỏ qua. */
    @Transactional
    public void revoke(String raw) {
        repository.findByTokenHash(hash(raw)).ifPresent(t -> repository.revokeFamily(t.getFamilyId(), now()));
    }

    /** Đăng xuất mọi thiết bị. */
    @Transactional
    public void revokeAllOfUser(int userId) {
        repository.revokeAllOfUser(userId, now());
    }

    @Scheduled(cron = "0 45 3 * * ?", zone = "Asia/Ho_Chi_Minh")
    @SchedulerLock(name = "refresh-token-cleanup", lockAtLeastFor = "PT1M")
    @Transactional
    public void deleteExpired() {
        repository.deleteExpired(now());
    }

    private IssuedToken create(int userId, String familyId, LocalDateTime now, LocalDateTime expiresAt) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setFamilyId(familyId);
        token.setTokenHash(hash(raw));
        token.setCreatedAt(now);
        token.setExpiresAt(expiresAt);
        repository.save(token);
        return new IssuedToken(userId, raw, Duration.between(now, expiresAt));
    }

    /** SHA-256 là đủ: token là 256 bit ngẫu nhiên, không đoán được như mật khẩu nên không cần BCrypt. */
    private static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
