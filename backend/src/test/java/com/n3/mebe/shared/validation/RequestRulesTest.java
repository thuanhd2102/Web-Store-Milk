package com.n3.mebe.shared.validation;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.user.dto.request.UserUpdateForAdminRequest;
import com.n3.mebe.user.dto.request.UserUpdateRequest;
import com.n3.mebe.voucher.dto.request.VoucherRequest;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestRulesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    // Cùng quy tắc với app: spring.jackson.use-jackson2-defaults=true
    private final JsonPart jsonPart = new JsonPart(
            JsonMapper.builderWithJackson2Defaults().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build(), validator);

    /** Thêm API mới mà quên @Valid thì quy tắc trong request không chạy: test này đỏ. */
    @Test
    void everyRequestBodyIsValidated() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<String> missing = new ArrayList<>();
        int bodies = 0;
        for (var bean : scanner.findCandidateComponents("com.n3.mebe")) {
            for (var method : Class.forName(bean.getBeanClassName()).getDeclaredMethods()) {
                for (var parameter : method.getParameters()) {
                    if (!parameter.isAnnotationPresent(RequestBody.class)) continue;
                    bodies++;
                    if (!parameter.isAnnotationPresent(Valid.class)) missing.add(method.toString());
                }
            }
        }
        assertThat(bodies).isGreaterThan(20);
        assertThat(missing).isEmpty();
    }

    @Test
    void adminUpdate_blankPasswordAndEmailMeanKeep_butShortPasswordIsRefused() {
        UserUpdateForAdminRequest request = new UserUpdateForAdminRequest();
        request.setFirstName("An");
        request.setLastName("Trần");
        for (String keep : new String[]{null, "", "  "}) {
            request.setPassword(keep);
            assertThat(fields(request)).isEmpty();
        }
        request.setPassword("12345");
        assertThat(fields(request)).containsExactly("password");
    }

    /** Tài khoản Google chưa có số điện thoại, ngày sinh vẫn sửa được hồ sơ. */
    @Test
    void profileUpdate_allowsMissingPhone() {
        UserUpdateRequest request = new UserUpdateRequest();
        request.setFirstName("An");
        request.setLastName("Trần");
        assertThat(fields(request)).isEmpty();
        request.setPhoneNumber("abc");
        assertThat(fields(request)).containsExactly("phoneNumber");
    }

    @Test
    void voucher_percentageOver100_orReversedDates_isRefused() {
        VoucherRequest request = new VoucherRequest();
        request.setDiscountType("Percentage");
        request.setDiscountValue(150);
        request.setStartDate(java.time.LocalDate.of(2026, 1, 2));
        request.setEndDate(java.time.LocalDate.of(2026, 1, 1));
        assertThat(fields(request)).containsExactlyInAnyOrder("percentageValid", "dateRangeValid");
        request.setDiscountType("Fixed Amount");
        request.setEndDate(null);
        assertThat(fields(request)).isEmpty();
    }

    @Test
    void multipartJson_isValidatedToo() {
        // FE gửi số dưới dạng chuỗi, giá giảm có thể để trống
        ProductRequest ok = jsonPart.read("""
                {"subCategoryId":"1","slug":"sua","name":"Sữa","price":"100000","salePrice":"","status":"Còn hàng","quantity":"5"}""",
                ProductRequest.class);
        assertThat(ok.getQuantity()).isEqualTo(5);
        assertThatThrownBy(() -> jsonPart.read("""
                {"subCategoryId":"","slug":"sua","name":"Sữa","price":"-1","status":"Còn hàng"}""", ProductRequest.class))
                .isInstanceOfSatisfying(ConstraintViolationException.class, e -> assertThat(e.getConstraintViolations())
                        .extracting(v -> v.getPropertyPath().toString()).containsExactlyInAnyOrder("subCategoryId", "price"));
        assertThatThrownBy(() -> jsonPart.read("{sai", ProductRequest.class)).isInstanceOf(AppException.class);
    }

    private Set<String> fields(Object request) {
        return validator.validate(request).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }
}
