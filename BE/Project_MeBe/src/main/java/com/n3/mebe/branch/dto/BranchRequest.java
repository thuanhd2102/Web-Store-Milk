package com.n3.mebe.branch.dto;

import com.n3.mebe.shared.validation.Rules;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code version} bắt buộc khi sửa, để hai người sửa cùng lúc không ghi đè nhau. */
public record BranchRequest(
        @NotBlank(message = "Vui lòng nhập mã cửa hàng")
        @Pattern(regexp = "[A-Z0-9_-]{2,20}", message = "Mã gồm 2-20 chữ in hoa không dấu, số, gạch ngang hoặc gạch dưới")
        String code,
        @NotBlank(message = "Vui lòng nhập tên cửa hàng")
        @Size(max = 100, message = "Tên tối đa 100 ký tự")
        String name,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự")
        String address,
        @Pattern(regexp = Rules.PHONE_OPTIONAL, message = Rules.PHONE_MSG)
        String phone,
        @NotNull(message = "Vui lòng chọn trạng thái")
        Boolean active,
        Long version) {
}
