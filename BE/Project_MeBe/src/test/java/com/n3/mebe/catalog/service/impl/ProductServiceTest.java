package com.n3.mebe.catalog.service.impl;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.repository.IProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    private static final int PRODUCT_ID = 10;

    @Mock
    private IProductRepository productRepository;

    @Mock
    private com.n3.mebe.catalog.repository.ISubCategoryRepository subCategoryRepository;
    @org.mockito.Spy
    private com.n3.mebe.catalog.mapper.ProductMapper productMapper = new com.n3.mebe.catalog.mapper.ProductMapper(null);

    @Mock
    private com.n3.mebe.wishlist.repository.IWishListRepository wishListRepository;
    @Mock
    private com.n3.mebe.notification.service.impl.SendMailService sendMailService;

    @InjectMocks
    private ProductService productService;

    /** Form mở từ trước không được ghi đè tồn, số đã bán; trạng thái còn/hết hàng do tồn quyết định. */
    @Test
    void updateProduct_neverTouchesStockOrSold() {
        Product product = givenProduct(product(5, ProductStatus.OUT_OF_STOCK));
        product.setTotalSold(7);
        when(subCategoryRepository.findBySubCateId(1)).thenReturn(new com.n3.mebe.catalog.entity.SubCategory());
        com.n3.mebe.catalog.dto.request.ProductRequest request = new com.n3.mebe.catalog.dto.request.ProductRequest();
        request.setSubCategoryId(1);
        request.setQuantity(999);
        request.setTotalSold(0);
        request.setStatus(ProductStatus.OUT_OF_STOCK);

        assertThat(productService.updateProduct(PRODUCT_ID, null, request)).isTrue();

        assertThat(product.getQuantity()).isEqualTo(5);
        assertThat(product.getTotalSold()).isEqualTo(7);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.IN_STOCK);
    }

    @Test
    void backInStock_failedMailKeepsCustomerWaiting() {
        var failed = new com.n3.mebe.wishlist.entity.WishList();
        var sent = new com.n3.mebe.wishlist.entity.WishList();
        when(wishListRepository.findWishListsByProduct(PRODUCT_ID, com.n3.mebe.wishlist.entity.WishListStatus.WAITING))
                .thenReturn(java.util.List.of(failed, sent));
        when(sendMailService.createSendEmailWishListNotifications(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new org.springframework.mail.MailSendException("SMTP lỗi")).thenReturn(true);

        productService.sendEmailWishListDone(PRODUCT_ID);

        assertThat(failed.getStatus()).isEqualTo(com.n3.mebe.wishlist.entity.WishListStatus.WAITING);
        assertThat(sent.getStatus()).isEqualTo(com.n3.mebe.wishlist.entity.WishListStatus.AVAILABLE);
    }

    @Test
    void deleteProduct_softDeletesAndSaves() {
        Product product = givenProduct(product(5, ProductStatus.IN_STOCK));

        productService.deleteProduct(PRODUCT_ID);

        assertThat(product.getStatus()).isEqualTo(ProductStatus.DISCONTINUED);
        verify(productRepository).save(product);
    }

    private Product givenProduct(Product product) {
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        return product;
    }

    private Product product(int quantity, ProductStatus status) {
        Product product = new Product();
        product.setProductId(PRODUCT_ID);
        product.setQuantity(quantity);
        product.setStatus(status);
        return product;
    }
}
