package com.n3.mebe.user.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CreateAddressRequest {

    private boolean isDefault;
    @NotBlank(message = "Vui lòng nhập tên gợi nhớ")
    @Size(max = 100, message = "Tên gợi nhớ tối đa 100 ký tự")
    private String title;
    @NotBlank(message = "Vui lòng nhập địa chỉ")
    @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự")
    private String address;

}
