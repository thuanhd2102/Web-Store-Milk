package com.n3.mebe.shared.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

class DuplicateKeysTest {

    @Test
    void knownIndex_givesItsOwnMessage() {
        assertThat(DuplicateKeys.find(error(2601, "Cannot insert duplicate key row in object 'dbo.user' with unique index 'UX_user_username'.")))
                .contains(ErrorCode.USERNAME_EXIST);
    }

    @Test
    void otherDuplicate_asksToRetry() {
        assertThat(DuplicateKeys.find(error(2627, "Violation of UNIQUE KEY constraint 'UQ__user__AB6E'.")))
                .contains(ErrorCode.CONCURRENT_MODIFICATION);
    }

    @Test
    void brokenRule_isNotReportedAsDuplicate() {
        assertThat(DuplicateKeys.find(error(547, "The INSERT statement conflicted with the CHECK constraint"))).isEmpty();
        assertThat(DuplicateKeys.find(new DataIntegrityViolationException("không có SQLException"))).isEmpty();
    }

    private static DataIntegrityViolationException error(int code, String message) {
        return new DataIntegrityViolationException("x", new SQLException(message, "23000", code));
    }
}
