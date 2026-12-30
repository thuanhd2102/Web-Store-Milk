package com.n3.mebe.catalog.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.catalog.dto.request.CategoryRequest;
import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.catalog.dto.request.SubCategoryRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.shared.validation.JsonPart;
import com.n3.mebe.catalog.dto.response.CategoryResponse;
import com.n3.mebe.catalog.dto.response.SubCategoryResponse;
import com.n3.mebe.catalog.service.ISubCategoryService;
import com.n3.mebe.catalog.service.impl.SubCategoryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class SubCategoryController  {

    private final ISubCategoryService subCategoryService;
    private final JsonPart jsonPart;


    @PreAuthorize("hasAuthority('category:manage')")
    @PostMapping(value = {"/api/v1/sub-categories", "/sub_category/create_sub_cate"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createCategory(
            @RequestPart( value ="img1" , required = false) MultipartFile img1,
            @RequestPart( value ="img2" , required = false) MultipartFile img2,
            @RequestPart("requestJson") String requestJson) {

        SubCategoryRequest subCategoryRequest = jsonPart.read(requestJson, SubCategoryRequest.class);
        boolean check = subCategoryService.createSubCategory(img1, img2, subCategoryRequest);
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
    @PutMapping(value = {"/api/v1/sub-categories/{id}", "/sub_category/update_sub_cate/subId={id}"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateCategory(
            @PathVariable("id") int subId,
            @RequestPart( value ="img1" , required = false) MultipartFile img1,
            @RequestPart( value ="img2" , required = false ) MultipartFile img2,
            @RequestPart("requestJson") String requestJson) {

        SubCategoryRequest subCategoryRequest = jsonPart.read(requestJson, SubCategoryRequest.class);
        boolean check = subCategoryService.updateSubCategory(subId,img1, img2, subCategoryRequest);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Sửa thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Sửa thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PreAuthorize("hasAuthority('category:manage')")
    @DeleteMapping({"/api/v1/sub-categories/{id}", "/sub_category/delete/subId={id}"})
    public ResponseEntity<?> deleteSubCategory(@PathVariable("id") int id){
        subCategoryService.deleteSubCategory(id);
        ResponseData  responseData  = new ResponseData();
        responseData.setDescription("Xóa thành công");
        responseData.setSuccess(true);
        responseData.setStatus(200);
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }


    /**
     * Response from client
     *
     */

    @GetMapping({"/api/v1/sub-categories", "/sub_category/list_all"})
    List<SubCategoryResponse> listAll() {
        return subCategoryService.getSubCategoriesResponse();
    }

    // get list SubCate bu Cate name
    @GetMapping({"/api/v1/sub-categories/category/{cate}", "/sub_category/list/{cate}"})
    List<SubCategoryResponse> listByNameCategory(@PathVariable("cate") String cate) {
        return subCategoryService.getSubCategoriesResponse(cate);
    }

    // get SubCate by slug
    @GetMapping({"/api/v1/sub-categories/slug/{slug}", "/sub_category/{slug}"})
    List<SubCategoryResponse> getSubCategoryBySlug(@PathVariable("slug") String slug) {
        return subCategoryService.getSubCategoriesBySlug(slug);
    }

    //get SubCate by Id
    @GetMapping({"/api/v1/sub-categories/{id}", "/sub_category/sub_cateId={id}"})
    SubCategoryResponse getCategoryByID(@PathVariable("id") int subCateId) {
        return subCategoryService.getSubCategoriesByIdResponse(subCateId);
    }

}
