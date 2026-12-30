package com.n3.mebe.catalog.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CategoryRequest {
    @NotBlank(message = "Vui lòng nhập tên danh mục")
    @Size(max = 100, message = "Tên danh mục tối đa 100 ký tự")
    private String name;
    @NotBlank(message = "Vui lòng nhập slug")
    @Size(max = 255, message = "Slug tối đa 255 ký tự")
    private String slug;
}
