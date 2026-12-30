package com.n3.mebe.catalog.mapper;

import com.n3.mebe.catalog.dto.response.CategoryResponse;
import com.n3.mebe.catalog.entity.Category;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getCategoryId(), category.getName(), category.getSlug());
    }

    public List<CategoryResponse> toResponseList(List<Category> categories) {
        return categories.stream().map(this::toResponse).toList();
    }
}
