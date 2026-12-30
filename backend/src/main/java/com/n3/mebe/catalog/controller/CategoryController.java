package com.n3.mebe.catalog.controller;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.catalog.dto.request.CategoryRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.catalog.dto.response.CategoryResponse;

import com.n3.mebe.catalog.entity.Category;
import com.n3.mebe.catalog.service.ICategoryService;
import com.n3.mebe.catalog.service.impl.CategoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CategoryController {

    private final ICategoryService categoryService;


    /**
     *  Request from Client
     *
     */

    @PreAuthorize("hasAuthority('category:manage')")
    @PostMapping({"/api/v1/categories", "/category/create_cate"})
    public ResponseEntity<?> createCategory(@Valid @RequestBody CategoryRequest request) {
        boolean check = categoryService.createCategory(request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Tạo thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Tao thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PreAuthorize("hasAuthority('category:manage')")
    @PutMapping({"/api/v1/categories/{id}", "/category/update_cate/cateId={id}"})
    public ResponseEntity<?> updateCategory(@PathVariable("id") int id, @Valid @RequestBody CategoryRequest request) {
        boolean check = categoryService.updateCategory(id,request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Cập nhật thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Cập nhật thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PreAuthorize("hasAuthority('category:manage')")
    @DeleteMapping({"/api/v1/categories/{id}", "/category/delete_cate/cateId={id}"})
    public String deleteCategory(@PathVariable("id") int id) {
        categoryService.deleteCategory(id);
        return "Xóa thành công";
    }

    /**
     * Response to Client
     *
     */

    @GetMapping({"/api/v1/categories", "/category/list"})
    List<CategoryResponse> list() {
        return categoryService.getListCategory();
    }

    @GetMapping({"/api/v1/categories/slug/{slug}", "/category/slug={slug}"})
    CategoryResponse getCategoryBySlug(@PathVariable("slug") String slug) {
        return categoryService.getCategoryBySlug(slug);
    }

    @GetMapping({"/api/v1/categories/{id}", "/category/cateId={id}"})
    CategoryResponse getCategoryByID(@PathVariable("id") int cateId) {
        return categoryService.getCategoryByIdResponse(cateId);
    }
}
