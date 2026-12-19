package com.n3.mebe.order.service.impl;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.order.dto.request.OrderItemRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.service.IOrderPricingService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.voucher.service.IVoucherService;
import com.n3.mebe.voucher.service.VoucherDiscount;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderPricingService implements IOrderPricingService {

    private final IProductService productService;

    private final IVoucherService voucherService;

    @Override
    public Map<Integer, Integer> normalizeItems(List<OrderItemRequest> items) {
        if (items == null || items.isEmpty()) {
            throw new AppException(ErrorCode.INVALID_ORDER_ITEM);
        }
        Map<Integer, Integer> result = new TreeMap<>();
        for (OrderItemRequest item : items) {
            // Số lượng âm trước đây làm tồn kho TĂNG lên khi "trừ kho"
            if (item == null || item.getProductId() <= 0 || item.getQuantity() <= 0) {
                throw new AppException(ErrorCode.INVALID_ORDER_ITEM);
            }
            result.merge(item.getProductId(), item.getQuantity(), Math::addExact);
        }
        return result;
    }

    @Override
    public PricedCart priceItems(Map<Integer, Integer> quantityByProductId) {
        Map<Integer, Product> products = productService.getProductsByIds(quantityByProductId.keySet()).stream()
                .collect(Collectors.toMap(Product::getProductId, Function.identity()));

        List<PricedLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<Integer, Integer> entry : quantityByProductId.entrySet()) {
            Product product = products.get(entry.getKey());
            if (product == null) {
                throw new AppException(ErrorCode.PRODUCT_NO_EXIST);
            }
            if (product.getStatus() == ProductStatus.DISCONTINUED) {
                throw new AppException(ErrorCode.PRODUCT_NOT_FOR_SALE);
            }
            BigDecimal price = product.getPrice();
            if (price == null || price.signum() < 0) {
                throw new AppException(ErrorCode.PRODUCT_NOT_FOR_SALE);
            }
            BigDecimal unitPrice = effectiveUnitPrice(product);
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(entry.getValue()));
            lines.add(new PricedLine(product, entry.getValue(), price, unitPrice, lineTotal));
            subtotal = subtotal.add(lineTotal);
        }
        return new PricedCart(List.copyOf(lines), subtotal);
    }

    @Override
    public OrderQuote quote(PlaceOrderRequest request, Integer userId) {
        PricedCart cart = priceItems(normalizeItems(request.getItem()));
        // Kiểm tra sơ bộ (không khoá): việc trừ kho thật sự vẫn do reserveStock lúc tạo đơn quyết định
        for (PricedLine line : cart.lines()) {
            if (line.product().getQuantity() < line.quantity()) {
                throw new AppException(ErrorCode.PRODUCT_QUANTITY_END);
            }
        }
        VoucherDiscount voucher = request.getVoucherId() > 0
                ? voucherService.quoteDiscount(request.getVoucherId(), cart.subtotal(), userId)
                : null;
        return toQuote(cart, voucher);
    }

    static OrderQuote toQuote(PricedCart cart, VoucherDiscount voucher) {
        BigDecimal discount = voucher != null ? voucher.discount() : BigDecimal.ZERO;
        return new OrderQuote(cart, voucher, discount, cart.subtotal().subtract(discount));
    }

    /** Giống FE: dùng giá sale nếu > 0, không thì giá gốc. */
    static BigDecimal effectiveUnitPrice(Product product) {
        BigDecimal sale = product.getSalePrice();
        return sale != null && sale.signum() > 0 ? sale : product.getPrice();
    }
}
