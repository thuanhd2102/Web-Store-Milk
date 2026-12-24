package com.n3.mebe.shared.validation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Đọc phần JSON trong request multipart (ảnh + JSON) và kiểm tra như {@code @Valid @RequestBody}. */
@Component
@RequiredArgsConstructor
public class JsonPart {

    private final ObjectMapper objectMapper;
    private final Validator validator;

    public <T> T read(String json, Class<T> type) {
        T value;
        try {
            value = objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        if (value == null) throw new AppException(ErrorCode.INVALID_REQUEST);
        var violations = validator.validate(value);
        if (!violations.isEmpty()) throw new ConstraintViolationException(violations);
        return value;
    }
}
