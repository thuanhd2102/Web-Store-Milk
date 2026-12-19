package com.n3.mebe.catalog.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.n3.mebe.catalog.dto.request.CategoryRequest;
import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.catalog.dto.request.SubCategoryRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.catalog.dto.response.CategoryResponse;
import com.n3.mebe.catalog.dto.response.SubCategoryResponse;
import com.n3.mebe.catalog.service.ISubCategoryService;
import com.n3.mebe.catalog.service.impl.SubCategoryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/sub_category")
@RequiredArgsConstructor
public class SubCategoryController  {

    private final ISubCategoryService subCategoryService;


    @PreAuthorize("hasAuthority('category:manage')")
    @PostMapping(value = "/create_sub_cate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createCategory(
            @RequestPart( value ="img1" , required = false) MultipartFile img1,
            @RequestPart( value ="img2" , required = false) MultipartFile img2,
            @RequestPart("requestJson") String requestJson) {

        ObjectMapper objectMapper = new ObjectMapper();
        SubCategoryRequest subCategoryRequest;
        try {
            subCategoryRequest = objectMapper.readValue(requestJson, SubCategoryRequest.class);
        } catch (IOException e) {
            return new ResponseEntity<>("Invalid SubCate JSON", HttpStatus.BAD_REQUEST);
        }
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
    @PutMapping(value = "/update_sub_cate/subId={id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateCategory(
            @PathVariable("id") int subId,
            @RequestPart( value ="img1" , required = false) MultipartFile img1,
            @RequestPart( value ="img2" , required = false ) MultipartFile img2,
            @RequestPart("requestJson") String requestJson) {

        ObjectMapper objectMapper = new ObjectMapper();
        SubCategoryRequest subCategoryRequest;
        try {
            subCategoryRequest = objectMapper.readValue(requestJson, SubCategoryRequest.class);
        } catch (IOException e) {
            return new ResponseEntity<>("Invalid SubCate JSON", HttpStatus.BAD_REQUEST);
        }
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
    @DeleteMapping("/delete/subId={id}")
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

    @GetMapping("/list_all")
    List<SubCategoryResponse> listAll() {
        return subCategoryService.getSubCategoriesResponse();
    }

    // get list SubCate bu Cate name
    @GetMapping("/list/{cate}")
    List<SubCategoryResponse> listByNameCategory(@PathVariable("cate") String cate) {
        return subCategoryService.getSubCategoriesResponse(cate);
    }

    // get SubCate by slug
    @GetMapping("/{slug}")
    List<SubCategoryResponse> getSubCategoryBySlug(@PathVariable("slug") String slug) {
        return subCategoryService.getSubCategoriesBySlug(slug);
    }

    //get SubCate by Id
    @GetMapping("/sub_cateId={id}")
    SubCategoryResponse getCategoryByID(@PathVariable("id") int subCateId) {
        return subCategoryService.getSubCategoriesByIdResponse(subCateId);
    }

}
