package com.n3.mebe.shared.exception;


import com.n3.mebe.shared.dto.ApiResponse;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(value = RuntimeException.class)
    ResponseEntity<ApiResponse<Object>> handleRuntimeException(RuntimeException e, HttpServletRequest request) {
        // Client chỉ nhận thông báo chung, nên đây là dấu vết duy nhất. Không ghi query string: có thể chứa OTP, token
        log.error("Lỗi chưa xử lý ở {} {}", request.getMethod(), request.getRequestURI(), e);
        ApiResponse<Object> apiResponse = ApiResponse.builder()
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .message(ErrorCode.UNCATEGORIZED_EXCEPTION.getMessage())
                .data(null)
                .pageSize(null)
                .currentPage(null)
                .build();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(apiResponse);
    }

    // Trùng giá trị do hai người ghi cùng lúc -> thông báo như lúc code tự kiểm tra; còn lại là lỗi của mình -> 500
    @ExceptionHandler(value = DataIntegrityViolationException.class)
    ResponseEntity<ApiResponse<Object>> handleDataIntegrity(DataIntegrityViolationException e, HttpServletRequest request) {
        return DuplicateKeys.find(e).map(code -> handleAppException(new AppException(code)))
                .orElseGet(() -> handleRuntimeException(e, request));
    }

    // @Version lệch: bản ghi đã bị request khác sửa trong lúc này -> 409, client tải lại rồi thử lại
    @ExceptionHandler(value = {ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    ResponseEntity<ApiResponse<Object>> handleOptimisticLock(Exception e) {
        ApiResponse<Object> apiResponse = ApiResponse.builder()
                .status(HttpStatus.CONFLICT.value())
                .message(ErrorCode.CONCURRENT_MODIFICATION.getMessage())
                .data(null)
                .pageSize(null)
                .currentPage(null)
                .build();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(apiResponse);
    }

    // JSON sai định dạng hoặc giá trị enum không hợp lệ (vd. status = "abc")
    @ExceptionHandler(value = {HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, MissingServletRequestPartException.class})
    ResponseEntity<ApiResponse<Object>> handleBadRequest(Exception e) {
        ApiResponse<Object> apiResponse = ApiResponse.builder()
                .status(HttpStatus.BAD_REQUEST.value())
                .message(ErrorCode.INVALID_REQUEST.getMessage())
                .data(null)
                .pageSize(null)
                .currentPage(null)
                .build();
        return ResponseEntity.badRequest().body(apiResponse);
    }


    // @Valid @RequestBody
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    ResponseEntity<ApiResponse<Object>> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        Map<String, String> errors = new TreeMap<>();
        e.getFieldErrors().forEach(f -> addError(errors, f.getField(), f.getDefaultMessage()));
        return invalid(errors);
    }

    // Quy tắc đặt thẳng trên @RequestParam (và @Valid @RequestBody nằm cùng method đó)
    @ExceptionHandler(value = HandlerMethodValidationException.class)
    ResponseEntity<ApiResponse<Object>> handleMethodValidation(HandlerMethodValidationException e) {
        Map<String, String> errors = new TreeMap<>();
        e.getParameterValidationResults().forEach(r -> r.getResolvableErrors().forEach(x -> addError(errors,
                x instanceof FieldError f ? f.getField() : r.getMethodParameter().getParameterName(), x.getDefaultMessage())));
        return invalid(errors);
    }

    // Phần JSON của request multipart (JsonPart)
    @ExceptionHandler(value = ConstraintViolationException.class)
    ResponseEntity<ApiResponse<Object>> handleConstraintViolation(ConstraintViolationException e) {
        Map<String, String> errors = new TreeMap<>();
        e.getConstraintViolations().forEach(v -> addError(errors, v.getPropertyPath().toString(), v.getMessage()));
        return invalid(errors);
    }

    /** message của annotation là tên ErrorCode hoặc câu thông báo. Mỗi trường chỉ giữ một lỗi. */
    private static void addError(Map<String, String> errors, String field, String message) {
        String text = Arrays.stream(ErrorCode.values()).filter(c -> c.name().equals(message))
                .findFirst().map(ErrorCode::getMessage).orElse(message);
        errors.merge(field, text, (a, b) -> a.compareTo(b) <= 0 ? a : b);
    }

    /** 400; data = {trường: lỗi} để FE hiện dưới từng ô, message gộp các lỗi để hiện một thông báo. */
    private static ResponseEntity<ApiResponse<Object>> invalid(Map<String, String> errors) {
        ApiResponse<Object> apiResponse = ApiResponse.builder()
                .status(HttpStatus.BAD_REQUEST.value())
                .message(errors.values().stream().distinct().collect(Collectors.joining(". ")))
                .data(errors)
                .pageSize(null)
                .currentPage(null)
                .build();
        return ResponseEntity.badRequest().body(apiResponse);
    }

    @ExceptionHandler(value = AppException.class)
    ResponseEntity<ApiResponse<Object>> handleAppException(AppException e) {
        ErrorCode errorCode = e.getErrorCode();
        ApiResponse<Object> apiResponse = ApiResponse.builder()
                .status(errorCode.getHttpStatus().value())
                .message(errorCode.getMessage())
                .data(null)
                .pageSize(null)
                .currentPage(null)
                .build();
        return ResponseEntity.status(errorCode.getHttpStatus()).body(apiResponse);
    }

    // @PreAuthorize bị từ chối. Phải khai báo riêng, nếu không handler RuntimeException ở trên sẽ biến nó thành 500.
    // Chưa đăng nhập -> 401, đã đăng nhập nhưng thiếu quyền -> 403.
    @ExceptionHandler(value = AccessDeniedException.class)
    ResponseEntity<ApiResponse<Object>> handleAccessDenied(AccessDeniedException e) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean anonymous = auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated();
        return handleAppException(new AppException(anonymous ? ErrorCode.UNAUTHENTICATED : ErrorCode.ACCESS_DENIED));
    }

    @ExceptionHandler(value = AuthenticationException.class)
    ResponseEntity<ApiResponse<Object>> handleAuthentication(AuthenticationException e) {
        return handleAppException(new AppException(ErrorCode.UNAUTHENTICATED));
    }
}
