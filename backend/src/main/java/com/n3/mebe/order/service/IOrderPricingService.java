package com.n3.mebe.order.service;

import com.n3.mebe.catalog.api.ProductInfo;
import com.n3.mebe.order.dto.request.OrderItemRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.voucher.api.VoucherDiscount;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Tính tiền đơn hàng hoàn toàn phía server, từ giá trong DB và voucher.
 * Giá, tổng tiền client gửi lên không bao giờ được dùng.
 */
public interface IOrderPricingService {

    /**
     * Gộp các dòng trùng sản phẩm, kiểm tra số lượng hợp lệ. Kết quả sắp theo productId.
     * @throws com.n3.mebe.shared.exception.AppException INVALID_ORDER_ITEM nếu danh sách rỗng hoặc số lượng không hợp lệ
     */
    Map<Integer, Integer> normalizeItems(List<OrderItemRequest> items);

    /** Tính giá từng dòng và tạm tính (chưa trừ voucher). */
    PricedCart priceItems(Map<Integer, Integer> quantityByProductId);

    /** Báo giá cả đơn (tạm tính, giảm giá, tổng) mà không trừ kho, không trừ lượt voucher. */
    OrderQuote quote(PlaceOrderRequest request, Integer userId);

    /**
     * @param price     giá gốc của sản phẩm
     * @param unitPrice giá bán thực tế (giá sale nếu có, không thì giá gốc)
     */
    record PricedLine(ProductInfo product, int quantity, BigDecimal price, BigDecimal unitPrice, BigDecimal lineTotal) {
    }

    record PricedCart(List<PricedLine> lines, BigDecimal subtotal) {
    }

    /** @param voucher null nếu không dùng voucher */
    record OrderQuote(PricedCart cart, VoucherDiscount voucher, BigDecimal discount, BigDecimal total) {
    }
}
