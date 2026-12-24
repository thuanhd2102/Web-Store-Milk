package com.n3.mebe.auth.service.impl;

import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class OtpServiceTest {

    /** Redis giả trong bộ nhớ, không mô phỏng TTL. */
    private final Map<String, String> store = new HashMap<>();
    private OtpService service;

    @BeforeEach
    void setUp() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenAnswer(i -> store.get(i.<String>getArgument(0)));
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenAnswer(i -> store.putIfAbsent(i.getArgument(0), i.getArgument(1)) == null);
        when(values.increment(anyString())).thenAnswer(i -> Long.valueOf(
                store.merge(i.getArgument(0), "1", (a, b) -> String.valueOf(Integer.parseInt(a) + 1))));
        org.mockito.Mockito.doAnswer(i -> store.put(i.getArgument(0), i.getArgument(1)))
                .when(values).set(anyString(), anyString(), any(Duration.class));
        when(redis.hasKey(anyString())).thenAnswer(i -> store.containsKey(i.<String>getArgument(0)));
        when(redis.delete(anyString())).thenAnswer(i -> store.remove(i.<String>getArgument(0)) != null);
        when(redis.delete(anyCollection())).thenAnswer(i -> {
            i.<Collection<String>>getArgument(0).forEach(store::remove);
            return 1L;
        });
        service = new OtpService(redis);
    }

    @Test
    void correctCode_verifiesThatEmail_once() {
        String otp = service.issue("A@mail.com ");

        service.verify("a@mail.com", otp);

        assertThatCode(() -> service.requireVerified("a@mail.com")).doesNotThrowAnyException();
        assertCode(ErrorCode.OTP_INVALID, () -> service.verify("a@mail.com", otp));
    }

    @Test
    void codeOfAnotherEmail_isRejected() {
        service.issue("victim@mail.com");
        String attackerOtp = service.issue("attacker@mail.com");
        store.put("otp:code:victim@mail.com", attackerOtp.equals("000000") ? "111111" : "000000");

        assertCode(ErrorCode.OTP_INVALID, () -> service.verify("victim@mail.com", attackerOtp));
        assertCode(ErrorCode.EMAIL_NOT_VERIFIED, () -> service.requireVerified("victim@mail.com"));
    }

    @Test
    void afterFiveWrongGuesses_evenTheRightCodeFails() {
        String otp = service.issue("a@mail.com");
        for (int i = 0; i < OtpService.MAX_ATTEMPTS; i++) {
            assertCode(ErrorCode.OTP_INVALID, () -> service.verify("a@mail.com", "sai"));
        }

        assertCode(ErrorCode.OTP_TOO_MANY_ATTEMPTS, () -> service.verify("a@mail.com", otp));
        assertCode(ErrorCode.OTP_INVALID, () -> service.verify("a@mail.com", otp));
    }

    @Test
    void resend_waitsForCooldown_unlessMailFailed() {
        service.issue("a@mail.com");
        assertCode(ErrorCode.OTP_RESEND_TOO_SOON, () -> service.issue("a@mail.com"));

        service.discard("a@mail.com");
        assertThat(service.issue("a@mail.com")).matches("\\d{6}");
    }

    private static void assertCode(ErrorCode expected, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(expected);
    }
}
