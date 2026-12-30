package com.n3.mebe.shared.idempotency;

import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;

/**
 * @param key         hash của Idempotency-Key, đã gắn với người gửi (người khác dùng cùng khoá không đụng nhau)
 * @param fingerprint hash nội dung request, để phát hiện dùng lại khoá cho một đơn khác
 */
public record IdempotencyToken(String key, String fingerprint) {

    /** Cùng khoá nhưng nội dung khác: không được trả kết quả của đơn cũ như thể đơn mới đã đặt xong. */
    public void requireSameRequest(String savedFingerprint) {
        if (!fingerprint.equals(savedFingerprint)) {
            throw new AppException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
        }
    }
}
