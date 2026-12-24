package com.n3.mebe.shared.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class IdempotencyTokenFactory {

    private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9_-]{8,100}");

    private final ObjectMapper objectMapper;

    /**
     * @param rawKey header Idempotency-Key; null/rỗng (client cũ) → không chống trùng
     * @param userId null nếu là khách vãng lai
     */
    public Optional<IdempotencyToken> create(String rawKey, Integer userId, Object request) {
        if (rawKey == null || rawKey.isBlank()) {
            return Optional.empty();
        }
        if (!VALID_KEY.matcher(rawKey).matches()) {
            throw new AppException(ErrorCode.IDEMPOTENCY_KEY_INVALID);
        }
        try {
            return Optional.of(new IdempotencyToken(
                    sha256((userId == null ? "guest" : "user:" + userId) + "|" + rawKey),
                    sha256(objectMapper.writeValueAsString(request))));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không tạo được dấu vân tay của request", e);
        }
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
