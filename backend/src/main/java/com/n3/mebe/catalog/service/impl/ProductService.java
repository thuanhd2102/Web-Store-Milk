package com.n3.mebe.catalog.service.impl;

import com.n3.mebe.catalog.api.ProductInfo;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import com.n3.mebe.shared.dto.Paging;
import com.n3.mebe.shared.dto.PageResponse;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;


import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.catalog.dto.response.ProductResponse;
import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.api.ProductStatus;
import com.n3.mebe.catalog.entity.SubCategory;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.catalog.repository.ISubCategoryRepository;
import com.n3.mebe.catalog.mapper.ProductMapper;
import com.n3.mebe.shared.storage.service.ICloudinaryService;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.catalog.api.ProductCreatedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService implements IProductService {

    private static final String IMAGE_FOLDER = "Product";

    private final IProductRepository productRepository;

    private final ICloudinaryService cloudinaryService;

    private final ISubCategoryRepository iSubCategoryRepository;

    private final ProductMapper productMapper;

    private final ApplicationEventPublisher eventPublisher;


    /**
     *  Request from Client
     *
     */

    private SubCategory requireSubCategory(int id) {
        SubCategory subCategory = iSubCategoryRepository.findBySubCateId(id);
        if (subCategory == null) throw new AppException(ErrorCode.SUB_CATEGORY_NO_EXIST);
        return subCategory;
    }

    // <editor-fold default state="collapsed" desc="Create Product">
    /** Số lượng nhập lúc tạo được ghi sổ vào kho online, cùng transaction với sản phẩm. */
    @Override
    @Transactional
    public boolean createProduct(MultipartFile file, ProductRequest request) {
        SubCategory subCategory = requireSubCategory(request.getSubCategoryId());
        Product product = new Product();
        product.setImages(cloudinaryService.saveFileToFolder(file, IMAGE_FOLDER));
        product.setSubCategory(subCategory);
        productMapper.applyRequestToProduct(request, product);
        product.setTotalSold(request.getTotalSold());
        product.setProductView(request.getProductView());
        product.setStatus(statusFor(request.getStatus(), 0));
        Instant now = Instant.now();
        product.setCreateAt(now);
        product.setUpdateAt(now);
        productRepository.saveAndFlush(product);
        eventPublisher.publishEvent(new ProductCreatedEvent(product.getProductId(), request.getQuantity()));
        return true;
    }// </editor-fold>

    //  <editor-fold default state="collapsed" desc="Update Product">
    /**
     * Sửa thông tin sản phẩm. Số lượng, số đã bán và lượt xem trong request bị bỏ qua: chúng thay đổi theo
     * phiếu kho và đơn hàng, form mở từ trước không được ghi đè.
     */
    @Override
    @Transactional
    public boolean updateProduct(int id, MultipartFile file, ProductRequest request) {
        Product product = productRepository.findById(id).
                orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NO_EXIST));
        SubCategory subCategory = requireSubCategory(request.getSubCategoryId());
        if (file != null) {
            product.setImages(cloudinaryService.saveFileToFolder(file, IMAGE_FOLDER));
        }
        product.setSubCategory(subCategory);
        productMapper.applyRequestToProduct(request, product);
        product.setStatus(statusFor(request.getStatus(), product.getQuantity()));
        product.setUpdateAt(Instant.now());
        productRepository.save(product);
        return true;
    }// </editor-fold>

    /** Người dùng chỉ chọn bán hay ngừng bán; còn hàng hay hết hàng do tồn quyết định. */
    private static ProductStatus statusFor(ProductStatus requested, int quantity) {
        if (requested == ProductStatus.DISCONTINUED) return requested;
        return quantity > 0 ? ProductStatus.IN_STOCK : ProductStatus.OUT_OF_STOCK;
    }

    // <editor-fold default state="collapsed" desc="Set Status Product">
    @Override
    @Transactional
    public boolean setStatus(int prId, ProductStatus status) {

        Product product = getProductById(prId);
        product.setStatus(status);
        product.setUpdateAt(Instant.now());
        productRepository.save(product);
        return true;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Delete Product">
    @Override
    @Transactional
    public void deleteProduct(int id) {
        Product product = getProductById(id);
        product.setStatus(ProductStatus.DISCONTINUED);
        product.setUpdateAt(Instant.now());
        productRepository.save(product);
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Delete Product">
    @Override
    @Transactional
    public void deleteProductReal(int id) {
        // Module này không biết ai đang dùng sản phẩm (đơn, sổ kho...), nên hỏi database: khoá ngoại sẽ chặn
        try {
            productRepository.deleteById(id);
            productRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new AppException(ErrorCode.PRODUCT_HAS_HISTORY);
        }
    }// </editor-fold>


    /** Mỗi nửa đêm rà lại nhãn "Hết hàng". Sản phẩm ngừng bán giữ nguyên. */
    @Scheduled(cron = "0 0 0 * * ?", zone = "Asia/Ho_Chi_Minh")
    @SchedulerLock(name = "product-status", lockAtLeastFor = "PT1M")
    @Transactional
    public void updateProductStatus() {
        productRepository.markAllEmpty(ProductStatus.IN_STOCK, ProductStatus.OUT_OF_STOCK);
    }

    /**
     *  Response to Client
     *
     */

    // <editor-fold default state="collapsed" desc="Get List Product">
    @Override
    public List<ProductResponse> getListProduct() {
        return productMapper.toResponseList(productRepository.findAll());
    }// </editor-fold>

    @Override
    public PageResponse<ProductResponse> getProductsPage(String name, int page, int size) {
        return PageResponse.of(productRepository.search(name.trim(), Paging.of(page, size, Sort.by(Sort.Direction.DESC, "productId")))
                .map(productMapper::toResponse));
    }

    // <editor-fold default state="collapsed" desc="GetList Product Id">
    @Override
    public Product getProductById(int id) {
        return productRepository.findById(id).orElseThrow( () -> new AppException(ErrorCode.PRODUCT_NO_EXIST));
    }// </editor-fold>

    @Override
    public List<ProductInfo> findProducts(java.util.Collection<Integer> ids) {
        return productRepository.findAllById(ids).stream().map(p -> new ProductInfo(p.getProductId(), p.getName(),
                p.getImages(), p.getPrice(), p.getSalePrice(), p.getStatus(), p.getQuantity())).toList();
    }

    // <editor-fold default state="collapsed" desc="Get Product By Id Response">
    @Override
    public ProductResponse getProductByIdResponse(int id) {
        Product product = getProductById(id);

        return productMapper.toResponse(product);
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get List Product Response By SubCate">
    @Override
    public List<ProductResponse> getProductResponseList(String slug) {
        return productMapper.toResponseList(productRepository.findBySubCategorySlug(slug));
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get List Product By Id Or Name">
    @Override
    public List<ProductResponse> getListProductByName(String name) {
        List<Product> productList = productRepository.findProductByName(name);

        if(productList == null) {
            throw new AppException(ErrorCode.PRODUCT_NO_EXIST);
        }

        return productMapper.toResponseList(productList);
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get List Product Created At Desc">
    @Override
    public List<ProductResponse> getListProductCreatedAtDesc() {
        return productMapper.toResponseList(productRepository.findAllProductByCreatedAtDesc());
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get List Product Created At Asc">
    @Override
    public List<ProductResponse> getListProductCreatedAtAsc() {
        return productMapper.toResponseList(productRepository.findAllProductByCreatedAtAsc());
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get List Product By Price Desc">
    @Override
    public List<ProductResponse> getListProductByPriceDesc() {
        return productMapper.toResponseList(productRepository.findAllProductByPriceDesc());
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get List Product By Price Acs">
    @Override
    public List<ProductResponse> getListProductByPriceAcs() {
        return productMapper.toResponseList(productRepository.findAllProductByPriceAsc());
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="sort Product By Price Min To Max">
    @Override
    public List<ProductResponse> sortProductByPriceMinToMax(BigDecimal min, BigDecimal max) {
        return productMapper.toResponseList(productRepository.sortProductByPriceMinToMax(min, max));
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="sort Product By A -> Z">
    @Override
    public List<ProductResponse> sortProductByAToZ() {
        return productMapper.toResponseList(productRepository.findAllByOrderByNameAsc());
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="sort Product By Z -> A">
    @Override
    public List<ProductResponse> sortProductByZToA() {
        return productMapper.toResponseList(productRepository.findAllByOrderByNameDesc());
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="get Product Best Seller">
    @Override
    public List<ProductResponse> getProductBestSeller() {
        return productMapper.toResponseList(productRepository.findAllByOrderByTotalSoldDesc());
    }// </editor-fold>


}
