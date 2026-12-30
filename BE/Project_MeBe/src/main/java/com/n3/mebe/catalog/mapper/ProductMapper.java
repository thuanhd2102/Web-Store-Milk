package com.n3.mebe.catalog.mapper;

import com.n3.mebe.catalog.dto.response.ProductSubCategoryResponse;
import com.n3.mebe.catalog.dto.response.ProductSummaryResponse;
import com.n3.mebe.catalog.entity.Category;
import com.n3.mebe.catalog.entity.SubCategory;
import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.catalog.dto.response.ProductResponse;
import com.n3.mebe.catalog.entity.Product;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ProductMapper {

    public ProductResponse toResponse(Product product) {
        return new ProductResponse(product.getProductId(), toSubCategoryResponse(product.getSubCategory()),
                product.getSlug(), product.getName(), product.getImages(), product.getDescription(),
                product.getPrice(), product.getSalePrice(), product.getStatus(), product.getTotalSold(),
                product.getQuantity(), product.getProductView(), product.getCreateAt(), product.getUpdateAt());
    }

    public ProductSummaryResponse toSummary(Product product) {
        if (product == null) {
            return null;
        }
        return new ProductSummaryResponse(product.getProductId(), product.getName(), product.getSlug(),
                product.getImages(), product.getPrice(), product.getSalePrice(), product.getStatus());
    }

    private ProductSubCategoryResponse toSubCategoryResponse(SubCategory subCategory) {
        if (subCategory == null) {
            return null;
        }
        Category category = subCategory.getCategory();
        ProductSubCategoryResponse.Category categoryResponse = category == null ? null
                : new ProductSubCategoryResponse.Category(category.getCategoryId(), category.getName(), category.getSlug());
        return new ProductSubCategoryResponse(subCategory.getSubCateId(), subCategory.getName(), subCategory.getSlug(),
                subCategory.getImage(), subCategory.getImage2(), categoryResponse);
    }

    public List<ProductResponse> toResponseList(List<Product> products) {
        return products.stream().map(this::toResponse).toList();
    }

    /** Các trường người dùng sửa được. Tồn, số đã bán, trạng thái, ảnh, danh mục do ProductService lo. */
    public void applyRequestToProduct(ProductRequest request, Product product) {
        product.setSlug(request.getSlug());
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setSalePrice(request.getSalePrice());
    }
}
