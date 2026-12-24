package com.n3.mebe.catalog.dto.request;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class SubCategoryRequest {

    @NotBlank(message = "Vui lòng chọn danh mục cha")
    private String categoryParentName;
    @NotBlank(message = "Vui lòng nhập tên tiểu danh mục")
    @Size(max = 100, message = "Tên tiểu danh mục tối đa 100 ký tự")
    private String name;
    @NotBlank(message = "Vui lòng nhập slug")
    @Size(max = 255, message = "Slug tối đa 255 ký tự")
    private String slug;

}
