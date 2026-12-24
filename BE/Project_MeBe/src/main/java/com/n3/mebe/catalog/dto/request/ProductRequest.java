package com.n3.mebe.catalog.dto.request;

import jakarta.validation.constraints.*;
import com.n3.mebe.shared.validation.Rules;
import java.math.BigDecimal;
import com.n3.mebe.catalog.entity.ProductStatus;

import com.n3.mebe.catalog.entity.SubCategory;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;


@Data
public class ProductRequest {

    @Min(value = 1, message = "Vui lòng chọn danh mục")
    private int subCategoryId;
    @NotBlank(message = "Vui lòng nhập slug")
    @Size(max = 100, message = "Slug tối đa 100 ký tự")
    private String slug;
    @NotBlank(message = "Vui lòng nhập tên sản phẩm")
    @Size(max = 255, message = "Tên sản phẩm tối đa 255 ký tự")
    private String name;
    private String description;
    @NotNull(message = Rules.MONEY_MSG)
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal price;
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal salePrice;
    @NotNull(message = "Vui lòng chọn trạng thái")
    private ProductStatus status;
    @Min(value = 0, message = "Số đã bán không thể âm")
    private int totalSold;
    @Min(value = 0, message = "Số lượng không thể âm")
    private int quantity;
    @Min(value = 0, message = "Lượt xem không thể âm")
    private int productView;

}