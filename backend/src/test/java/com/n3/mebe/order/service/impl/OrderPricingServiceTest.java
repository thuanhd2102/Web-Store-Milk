package com.n3.mebe.order.service.impl;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.order.dto.request.OrderItemRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.service.IOrderPricingService.OrderQuote;
import com.n3.mebe.order.service.IOrderPricingService.PricedCart;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.voucher.entity.Voucher;
import com.n3.mebe.voucher.service.IVoucherService;
import com.n3.mebe.voucher.service.VoucherDiscount;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderPricingServiceTest {

    @Mock
    private IProductService productService;
    @Mock
    private IVoucherService voucherService;

    @InjectMocks
    private OrderPricingService pricingService;

    @Test
    void normalizeItems_mergesDuplicateProducts() {
        Map<Integer, Integer> result = pricingService.normalizeItems(List.of(
                new OrderItemRequest(2, 1), new OrderItemRequest(1, 3), new OrderItemRequest(2, 4)));

        assertThat(result).containsExactly(Map.entry(1, 3), Map.entry(2, 5));
    }

    @Test
    void normalizeItems_rejectsZeroOrNegativeQuantity() {
        // Trước đây quantity âm làm "trừ kho" thành cộng kho
        assertError(() -> pricingService.normalizeItems(List.of(new OrderItemRequest(1, -5))), ErrorCode.INVALID_ORDER_ITEM);
        assertError(() -> pricingService.normalizeItems(List.of(new OrderItemRequest(1, 0))), ErrorCode.INVALID_ORDER_ITEM);
        assertError(() -> pricingService.normalizeItems(List.of()), ErrorCode.INVALID_ORDER_ITEM);
    }

    @Test
    void priceItems_usesDbPrices_salePriceWhenPresent() {
        givenProducts(product(1, "100000", "80000", 10), product(2, "50000", null, 10));

        PricedCart cart = pricingService.priceItems(Map.of(1, 2, 2, 1));

        assertThat(cart.subtotal()).isEqualByComparingTo("210000"); // 2 x 80.000 + 1 x 50.000
        assertThat(cart.lines()).hasSize(2);
    }

    @Test
    void priceItems_zeroSalePrice_fallsBackToPrice() {
        givenProducts(product(1, "100000", "0", 10));

        PricedCart cart = pricingService.priceItems(Map.of(1, 1));

        assertThat(cart.subtotal()).isEqualByComparingTo("100000");
    }

    @Test
    void priceItems_unknownProduct_isRejected() {
        givenProducts();

        assertError(() -> pricingService.priceItems(Map.of(99, 1)), ErrorCode.PRODUCT_NO_EXIST);
    }

    @Test
    void priceItems_discontinuedProduct_isRejected() {
        Product p = product(1, "100000", null, 10);
        p.setStatus(ProductStatus.DISCONTINUED);
        givenProducts(p);

        assertError(() -> pricingService.priceItems(Map.of(1, 1)), ErrorCode.PRODUCT_NOT_FOR_SALE);
    }

    @Test
    void quote_ignoresClientTotal_andAppliesVoucher() {
        givenProducts(product(1, "100000", null, 10));
        PlaceOrderRequest request = request(3);
        request.setVoucherId(7);
        when(voucherService.quoteDiscount(7, new BigDecimal("300000"), 5))
                .thenReturn(new VoucherDiscount(new Voucher(), new BigDecimal("30000")));

        OrderQuote quote = pricingService.quote(request, 5);

        assertThat(quote.discount()).isEqualByComparingTo("30000");
        assertThat(quote.total()).isEqualByComparingTo("270000");
    }

    @Test
    void quote_notEnoughStock_isRejectedBeforePayment() {
        givenProducts(product(1, "100000", null, 2));

        assertError(() -> pricingService.quote(request(3), null), ErrorCode.PRODUCT_QUANTITY_END);
    }

    private PlaceOrderRequest request(int quantity) {
        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setItem(List.of(new OrderItemRequest(1, quantity)));
        return request;
    }

    private void givenProducts(Product... products) {
        when(productService.getProductsByIds(anyCollection())).thenReturn(List.of(products));
    }

    static Product product(int id, String price, String salePrice, int quantity) {
        Product p = new Product();
        p.setProductId(id);
        p.setPrice(new BigDecimal(price));
        p.setSalePrice(salePrice == null ? null : new BigDecimal(salePrice));
        p.setQuantity(quantity);
        p.setStatus(ProductStatus.IN_STOCK);
        return p;
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(code);
    }
}
