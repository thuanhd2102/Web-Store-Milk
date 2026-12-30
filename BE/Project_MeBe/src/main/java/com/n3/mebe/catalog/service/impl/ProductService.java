package com.n3.mebe.catalog.service.impl;

import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;


import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.catalog.dto.response.ProductResponse;
import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.wishlist.entity.WishListStatus;
import com.n3.mebe.catalog.entity.SubCategory;
import com.n3.mebe.wishlist.entity.WishList;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.catalog.repository.ISubCategoryRepository;
import com.n3.mebe.catalog.mapper.ProductMapper;
import com.n3.mebe.wishlist.repository.IWishListRepository;
import com.n3.mebe.shared.storage.service.ICloudinaryService;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.inventory.service.IStockService;
import com.n3.mebe.wishlist.service.IWishListService;
import com.n3.mebe.notification.service.impl.SendMailService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Date;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService implements IProductService {

    private final IProductRepository productRepository;

    private final ICloudinaryService cloudinaryService;

    private final ISubCategoryRepository iSubCategoryRepository;

    private final IWishListRepository wishListRepository;

    private final SendMailService sendMailService;

    private final ProductMapper productMapper;

    private final IStockService stockService;


    // <editor-fold default state="collapsed" desc="Send Email Wish List Done">
    /** Báo có hàng cho khách đang chờ. Mail của ai lỗi thì người đó vẫn ở trạng thái chờ, lần nhập sau gửi lại. */
    public void sendEmailWishListDone(int productId) {
        for (WishList wishList : wishListRepository.findWishListsByProduct(productId, WishListStatus.WAITING)) {
            wishList.setStatus(WishListStatus.AVAILABLE); // nội dung mail có ghi trạng thái
            if (notifyBackInStock(wishList)) {
                wishList.setUpdatedAt(new Date());
            } else {
                wishList.setStatus(WishListStatus.WAITING);
            }
            wishListRepository.save(wishList);
        }
    }// </editor-fold>

    private boolean notifyBackInStock(WishList wishList) {
        try {
            return sendMailService.createSendEmailWishListNotifications(wishList);
        } catch (RuntimeException e) {
            log.error("Không gửi được mail báo có hàng cho yêu cầu {}", wishList.getWishlistId(), e);
            return false;
        }
    }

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
        String imageUrl = upload(file);
        if (imageUrl == null) return false;

        Product product = new Product();
        product.setImages(imageUrl);
        product.setSubCategory(subCategory);
        productMapper.applyRequestToProduct(request, product);
        product.setTotalSold(request.getTotalSold());
        product.setProductView(request.getProductView());
        product.setStatus(statusFor(request.getStatus(), 0));
        Date now = new Date();
        product.setCreateAt(now);
        product.setUpdateAt(now);
        productRepository.saveAndFlush(product);
        stockService.openStock(product.getProductId(), request.getQuantity());
        return true;
    }// </editor-fold>

    //  <editor-fold default state="collapsed" desc="Update Product">
    /**
     * Sửa thông tin sản phẩm. Số lượng, số đã bán và lượt xem trong request bị bỏ qua: chúng thay đổi theo
     * phiếu kho và đơn hàng, form mở từ trước không được ghi đè.
     */
    @Override
    public boolean updateProduct(int id, MultipartFile file, ProductRequest request) {
        Product product = productRepository.findById(id).
                orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NO_EXIST));
        SubCategory subCategory = requireSubCategory(request.getSubCategoryId());
        if (file != null) {
            String imageUrl = upload(file);
            if (imageUrl == null) return false;
            product.setImages(imageUrl);
        }
        product.setSubCategory(subCategory);
        productMapper.applyRequestToProduct(request, product);
        product.setStatus(statusFor(request.getStatus(), product.getQuantity()));
        product.setUpdateAt(new Date());
        productRepository.save(product);
        return true;
    }// </editor-fold>

    /** Người dùng chỉ chọn bán hay ngừng bán; còn hàng hay hết hàng do tồn quyết định. */
    private static ProductStatus statusFor(ProductStatus requested, int quantity) {
        if (requested == ProductStatus.DISCONTINUED) return requested;
        return quantity > 0 ? ProductStatus.IN_STOCK : ProductStatus.OUT_OF_STOCK;
    }

    private String upload(MultipartFile file) {
        try {
            return cloudinaryService.saveFileToFolder(file, "Product");
        } catch (Exception e) {
            log.error("Không tải được ảnh sản phẩm", e);
            return null;
        }
    }

    // <editor-fold default state="collapsed" desc="Set Status Product">
    @Override
    public boolean setStatus(int prId, ProductStatus status) {

        Product product = getProductById(prId);
        product.setStatus(status);
        product.setUpdateAt(new Date());
        productRepository.save(product);
        return true;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Delete Product">
    @Override
    public void deleteProduct(int id) {
        Product product = getProductById(id);
        product.setStatus(ProductStatus.DISCONTINUED);
        product.setUpdateAt(new Date());
        productRepository.save(product);
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Delete Product">
    @Override
    public void deleteProductReal(int id) {
        productRepository.deleteById(id);
    }// </editor-fold>


    @Scheduled(cron = "0 0 0 * * ?", zone = "Asia/Ho_Chi_Minh") // Chạy hàng ngày vào lúc nửa đêm
    @Transactional // job chạy ngoài HTTP request -> không có OSIV, cần transaction để lazy-load
    public void updateProductStatus() {
        Date currentDate = new Date();
        List<Product> productList = productRepository.findAllByOrderByQuantityOut();
        for (Product product : productList) {
            product.setStatus(ProductStatus.OUT_OF_STOCK);
            product.setUpdateAt(currentDate);
            productRepository.save(product);
        }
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

    // <editor-fold default state="collapsed" desc="GetList Product Id">
    @Override
    public Product getProductById(int id) {
        return productRepository.findById(id).orElseThrow( () -> new AppException(ErrorCode.PRODUCT_NO_EXIST));
    }// </editor-fold>

    @Override
    public List<Product> getProductsByIds(java.util.Collection<Integer> ids) {
        return productRepository.findAllById(ids);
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
