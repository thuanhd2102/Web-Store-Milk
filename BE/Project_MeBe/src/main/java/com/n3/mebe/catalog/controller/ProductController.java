package com.n3.mebe.catalog.controller;

import com.n3.mebe.shared.dto.PageResponse;
import org.springframework.security.access.prepost.PreAuthorize;

import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;

import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.validation.JsonPart;
import com.n3.mebe.catalog.dto.response.ProductResponse;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.service.IProductService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/product")
@RequiredArgsConstructor
public class ProductController {

    private final IProductService productService;
    private final JsonPart jsonPart;



    /**
     * Request from Client
     *
     */

    // Create a product
    @PreAuthorize("hasAuthority('product:create')")
    @PostMapping(value = "/create_product", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createProduct(@RequestPart("file") MultipartFile file, @RequestPart("product") String productJson) {

        ProductRequest request = jsonPart.read(productJson, ProductRequest.class);
        ResponseData responseData = new ResponseData();
        boolean isSuccess = productService.createProduct(file, request);
        if (!isSuccess) throw new AppException(ErrorCode.PRODUCT_SAVE_FAILED);
        responseData.setData(isSuccess);
        return new ResponseEntity<>(responseData, HttpStatus.OK);
    }

    // Update a product by id
    @PreAuthorize("hasAuthority('product:update')")
    @PutMapping("/update_product={id}")
    public ResponseEntity<?> updateProduct(@PathVariable("id") int id,
                                           @RequestPart(value = "file", required = false) MultipartFile file,
                                           @RequestPart("product") String productJson) {

        ProductRequest request = jsonPart.read(productJson, ProductRequest.class);
        ResponseData responseData = new ResponseData();
        boolean isSuccess = productService.updateProduct(id ,file, request);
        if (!isSuccess) throw new AppException(ErrorCode.PRODUCT_SAVE_FAILED);
        responseData.setData(isSuccess);
        return new ResponseEntity<>(responseData, HttpStatus.OK);
    }

    @PreAuthorize("hasAuthority('product:update')")
    @PutMapping("/update_status/product_id={prId}")
    boolean updateStatus(@PathVariable("prId") int prId, @RequestParam ProductStatus status) {
        return productService.setStatus(prId, status);
    }

    // Delete product by id
    @PreAuthorize("hasAuthority('product:delete')")
    @DeleteMapping("/delete/product_id={id}")
    String deleteProduct(@PathVariable("id") int id) {
        productService.deleteProduct(id);
        return "Product deleted";
    }

    // Delete Real product by id
    @PreAuthorize("hasAuthority('product:delete')")
    @DeleteMapping("/delete_real/product_id={id}")
    String deleteProductReal(@PathVariable("id") int id) {
        productService.deleteProductReal(id);
        return "Product deleted real";
    }

    /**
     * Response to Client
     *
     */

    // Response list product
    @GetMapping("/list")
    List<ProductResponse> listProduct() {
        return productService.getListProduct();
    }

    @GetMapping("/page")
    PageResponse<ProductResponse> productsPage(@RequestParam(defaultValue = "") String name,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return productService.getProductsPage(name, page, size);
    }

    // Response a product by id
    @GetMapping("/{id}")
    ProductResponse productById(@PathVariable("id") int id) {
        return productService.getProductByIdResponse(id);
    }

    // Response product_subcategory
    @GetMapping("/list_subcate={slug}")
    List<ProductResponse> listProductBySubCate(@PathVariable("slug") String slug) {
        return productService.getProductResponseList(slug);
    }

    // Response list a product by id or name
    @GetMapping("/search")
    List<ProductResponse> searchProduct(@RequestParam String name) {
        return productService.getListProductByName(name);
    }

    // Response list a product sort by create at asc
    @GetMapping("/list/create_at_asc")
    List<ProductResponse> sortCreatAtAsc() {
        return productService.getListProductCreatedAtAsc();
    }

    // Response list a product sort by create at desc
    @GetMapping("/list/create_at_desc")
    List<ProductResponse> sortCreatAtDesc() {
        return productService.getListProductCreatedAtDesc();
    }

    @GetMapping("/list/price_desc")
    List<ProductResponse> sortProductByPriceDesc() {
        return productService.getListProductByPriceDesc();
    }

    @GetMapping("/list/price_asc")
    List<ProductResponse> sortProductByPriceAsc() {
        return productService.getListProductByPriceAcs();
    }

    // chua can
    @GetMapping("/list/sort_min_max")
    List<ProductResponse> sortProductByPriceAsc(@RequestParam BigDecimal min, @RequestParam BigDecimal max) {
        return productService.sortProductByPriceMinToMax(min, max);
    }

    @GetMapping("/list/acs_name")
    List<ProductResponse> sortProductAToZ() {
        return productService.sortProductByAToZ();
    }

    @GetMapping("/list/desc_name")
    List<ProductResponse> sortProductZToA() {
        return productService.sortProductByZToA();
    }

    @GetMapping("/list/best_seller")
    List<ProductResponse> getProductBestSeller() {
        return productService.getProductBestSeller();
    }

}
