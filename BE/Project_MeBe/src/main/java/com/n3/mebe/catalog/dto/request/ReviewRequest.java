package com.n3.mebe.catalog.dto.request;

import jakarta.validation.constraints.*;
import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.user.entity.User;
import lombok.Data;

import java.util.Date;


@Data
public class ReviewRequest {

    private int reviewId;
    private int userId;
    private int productId;
    @NotNull(message = "Vui lòng chọn số sao")
    @Pattern(regexp = "[1-5]", message = "Số sao phải từ 1 đến 5")
    private String rate;
    @Size(max = 2000, message = "Nhận xét tối đa 2000 ký tự")
    private String comment;

}
