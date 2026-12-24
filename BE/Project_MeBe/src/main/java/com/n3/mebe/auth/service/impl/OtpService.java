package com.n3.mebe.auth.service.impl;

import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.util.DataUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * OTP xác minh email. Mỗi mã gắn với đúng một email, nhập sai quá {@value #MAX_ATTEMPTS} lần thì phải xin mã mới.
 * Nhập đúng thì email được coi là đã xác minh trong 15 phút (đủ để điền form đăng ký).
 */
@Service
@RequiredArgsConstructor
public class OtpService {

    static final int MAX_ATTEMPTS = 5;

    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);
    private static final Duration VERIFIED_TTL = Duration.ofMinutes(15);

    private static final String CODE = "otp:code:";
    private static final String ATTEMPTS = "otp:attempts:";
    private static final String COOLDOWN = "otp:cooldown:";
    private static final String VERIFIED = "otp:verified:";

    private final StringRedisTemplate redis;

    /** Tạo mã mới cho email (mã cũ mất hiệu lực). Mỗi email chỉ xin được một mã mỗi phút. */
    public String issue(String email) {
        String id = normalize(email);
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(COOLDOWN + id, "1", RESEND_COOLDOWN))) {
            throw new AppException(ErrorCode.OTP_RESEND_TOO_SOON);
        }
        String otp = DataUtils.generateTempPwd(6);
        redis.opsForValue().set(CODE + id, otp, OTP_TTL);
        redis.delete(ATTEMPTS + id);
        return otp;
    }

    /** Gửi mail thất bại: bỏ mã để người dùng xin lại được ngay. */
    public void discard(String email) {
        String id = normalize(email);
        redis.delete(List.of(CODE + id, COOLDOWN + id));
    }

    /** @throws AppException OTP_INVALID (sai/hết hạn) hoặc OTP_TOO_MANY_ATTEMPTS */
    public void verify(String email, String otp) {
        String id = normalize(email);
        String code = redis.opsForValue().get(CODE + id);
        if (code == null) {
            throw new AppException(ErrorCode.OTP_INVALID);
        }
        // Đếm trước khi so sánh (INCR nguyên tử): gửi song song cũng không thử được quá số lần cho phép
        Long attempts = redis.opsForValue().increment(ATTEMPTS + id);
        redis.expire(ATTEMPTS + id, OTP_TTL);
        if (attempts == null || attempts > MAX_ATTEMPTS) {
            redis.delete(CODE + id);
            throw new AppException(ErrorCode.OTP_TOO_MANY_ATTEMPTS);
        }
        // delete trả true cho đúng một request nên mã chỉ dùng được một lần
        if (!code.equals(otp) || !Boolean.TRUE.equals(redis.delete(CODE + id))) {
            throw new AppException(ErrorCode.OTP_INVALID);
        }
        redis.delete(ATTEMPTS + id);
        redis.opsForValue().set(VERIFIED + id, "1", VERIFIED_TTL);
    }

    public void requireVerified(String email) {
        if (email == null || !Boolean.TRUE.equals(redis.hasKey(VERIFIED + normalize(email)))) {
            throw new AppException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
    }

    public void clearVerified(String email) {
        redis.delete(VERIFIED + normalize(email));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
