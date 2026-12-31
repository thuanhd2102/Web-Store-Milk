package com.n3.mebe.shared.exception;

import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;

/**
 * Hai người cùng ghi một giá trị không được trùng: cả hai qua được bước kiểm tra trong code, database chặn người sau.
 * Đổi lỗi của database thành thông báo người dùng hiểu được, dựa vào tên unique index (migration V12).
 */
final class DuplicateKeys {

    /** SQL Server: 2601 là trùng unique index, 2627 là trùng ràng buộc UNIQUE hoặc khoá chính. */
    private static final int DUPLICATE_INDEX = 2601;
    private static final int DUPLICATE_CONSTRAINT = 2627;

    private static final Map<String, ErrorCode> BY_INDEX = Map.of(
            "UX_user_username", ErrorCode.USERNAME_EXIST,
            "UX_user_phone", ErrorCode.PHONE_NUMBER_EXIST,
            "UX_voucher_code", ErrorCode.VOUCHER_CODE_EXIST,
            "UX_category_slug", ErrorCode.CATEGORY_SLUG_EXIST,
            "UX_subcategory_slug", ErrorCode.SUB_CATEGORY_SLUG_EXIST);

    private DuplicateKeys() {
    }

    /** Trống nếu lỗi không phải do trùng (thiếu cột bắt buộc, sai CHECK...): đó là lỗi code, phải là 500. */
    static Optional<ErrorCode> find(DataIntegrityViolationException e) {
        if (!(e.getMostSpecificCause() instanceof SQLException sql)
                || (sql.getErrorCode() != DUPLICATE_INDEX && sql.getErrorCode() != DUPLICATE_CONSTRAINT)) {
            return Optional.empty();
        }
        String message = String.valueOf(sql.getMessage());
        return Optional.of(BY_INDEX.entrySet().stream().filter(x -> message.contains("'" + x.getKey() + "'"))
                .findFirst().map(Map.Entry::getValue).orElse(ErrorCode.CONCURRENT_MODIFICATION));
    }
}
