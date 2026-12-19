package com.n3.mebe.catalog.service.impl;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    private static final int PRODUCT_ID = 10;

    @Mock
    private IProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void reserveStock_locksRowsInProductIdOrder_thenMarksEmptyOnes() {
        Map<Integer, Integer> items = new LinkedHashMap<>();
        items.put(30, 1);
        items.put(10, 2);
        when(productRepository.reserveStock(anyInt(), anyInt())).thenReturn(1);

        productService.reserveStock(items);

        InOrder order = inOrder(productRepository);
        order.verify(productRepository).reserveStock(10, 2);
        order.verify(productRepository).reserveStock(30, 1);
        order.verify(productRepository).markStatusWhenEmpty(items.keySet(), ProductStatus.OUT_OF_STOCK);
    }

    @Test
    void reserveStock_notEnoughStock_throwsAndStops() {
        Map<Integer, Integer> items = new LinkedHashMap<>();
        items.put(10, 2);
        items.put(20, 1);
        when(productRepository.reserveStock(10, 2)).thenReturn(0);

        assertThatThrownBy(() -> productService.reserveStock(items))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PRODUCT_QUANTITY_END);
        verify(productRepository, never()).reserveStock(20, 1);
        verify(productRepository, never()).markStatusWhenEmpty(anyCollection(), any());
    }

    @Test
    void releaseStock_restocksAsInStock() {
        productService.releaseStock(PRODUCT_ID, 3);

        verify(productRepository).releaseStock(PRODUCT_ID, 3, ProductStatus.IN_STOCK);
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
