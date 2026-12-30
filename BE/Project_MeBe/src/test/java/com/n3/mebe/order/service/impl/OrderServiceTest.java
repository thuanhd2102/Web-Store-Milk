package com.n3.mebe.order.service.impl;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.inventory.service.IStockService;
import com.n3.mebe.order.dto.request.CancelOrderRequest;
import com.n3.mebe.order.dto.request.OrderItemRequest;
import com.n3.mebe.order.dto.request.OrderRefundRequest;
import com.n3.mebe.order.dto.request.OrderStatusRequest;
import com.n3.mebe.order.dto.request.OrderUserCreateRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.order.entity.OrderDetail;
import com.n3.mebe.order.entity.OrderStatus;
import com.n3.mebe.order.event.OrderPlacedEvent;
import com.n3.mebe.order.mapper.OrderMapper;
import com.n3.mebe.order.repository.IOrderDetailsRepository;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.order.service.IOrderPricingService;
import com.n3.mebe.order.service.IOrderPricingService.PricedCart;
import com.n3.mebe.order.service.IOrderPricingService.PricedLine;
import com.n3.mebe.payment.entity.Payment;
import com.n3.mebe.payment.dto.GatewayPayment;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.entity.PaymentStatus;
import com.n3.mebe.payment.repository.IPaymentRepository;
import com.n3.mebe.payment.service.IPaymentService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.service.IUserService;
import com.n3.mebe.voucher.entity.Voucher;
import com.n3.mebe.voucher.service.IVoucherService;
import com.n3.mebe.voucher.service.VoucherDiscount;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final int ORDER_ID = 1;

    @Mock
    private IOrderRepository orderRepository;
    @Mock
    private IOrderDetailsRepository orderDetailsRepository;
    @Mock
    private IPaymentRepository paymentRepository;
    @Mock
    private IProductService productService;
    @Mock
    private IStockService stockService;
    @Mock
    private IOrderPricingService pricingService;
    @Mock
    private IVoucherService voucherService;
    @Mock
    private OrderMapper orderMapper;
    @Mock
    private IUserService userService;
    @Mock
    private IPaymentService paymentService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private OrderService orderService;

    // ---------- placeOrder ----------

    @Test
    void placeOrder_cod_usesServerPricesAndStatuses() {
        PlaceOrderRequest request = guestRequest();
        Map<Integer, Integer> quantities = givenCart(request, line(10, "100000", "80000", 2));
        when(stockService.sellOnline(eq(quantities), anyString())).thenReturn(3);

        Order order = orderService.placeOrder(request, PaymentMethod.COD, null);

        assertThat(order.getTotalAmount()).isEqualByComparingTo("160000");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_CONFIRMATION);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.UNPAID);
        assertThat(order.getOrderType()).isEqualTo(PaymentMethod.COD);
        assertThat(order.getUser()).isNull();
        assertThat(order.getEmail()).isEqualTo("guest@example.com");
        assertThat(order.getOrderCode()).hasSize(8);

        verify(stockService).sellOnline(quantities, order.getOrderCode());
        assertThat(order.getWarehouseId()).isEqualTo(3);
        OrderDetail detail = order.getOrderDetails().get(0);
        assertThat(detail.getPrice()).isEqualByComparingTo("100000");
        assertThat(detail.getSalePrice()).isEqualByComparingTo("80000");
        assertThat(detail.getQuantity()).isEqualTo(2);
        verify(paymentService).savePayment(order, null);
        verify(eventPublisher).publishEvent(any(OrderPlacedEvent.class));
    }

    @Test
    void placeOrder_outOfStock_createsNothing() {
        PlaceOrderRequest request = guestRequest();
        Map<Integer, Integer> quantities = givenCart(request, line(10, "100000", null, 2));
        when(stockService.sellOnline(eq(quantities), anyString())).thenThrow(new AppException(ErrorCode.PRODUCT_QUANTITY_END));

        assertThatThrownBy(() -> orderService.placeOrder(request, PaymentMethod.COD, null))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PRODUCT_QUANTITY_END);
        verify(orderRepository, never()).save(any());
        verify(paymentService, never()).savePayment(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void placeOrder_vnpayMemberWithVoucher_subtractsDiscountAndMarksPaid() {
        PlaceOrderRequest request = guestRequest();
        request.setGuest(null);
        request.setUserId(5);
        request.setVoucherId(7);
        User user = new User();
        user.setUserId(5);
        user.setEmail("member@example.com");
        when(userService.getUserById(5)).thenReturn(user);
        givenCart(request, line(10, "100000", null, 3));
        Voucher voucher = new Voucher();
        when(voucherService.applyForOrder(7, new BigDecimal("300000"), 5))
                .thenReturn(new VoucherDiscount(voucher, new BigDecimal("30000")));

        GatewayPayment paid = new GatewayPayment("REF-1", "TXN-1", new BigDecimal("270000"));
        Order order = orderService.placeOrder(request, PaymentMethod.VNPAY, paid);

        assertThat(order.getTotalAmount()).isEqualByComparingTo("270000");
        assertThat(order.getVoucher()).isSameAs(voucher);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PROCESSING);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(order.getUser()).isSameAs(user);
        verify(paymentService).savePayment(order, paid);
    }

    @Test
    void placeOrder_vnpayPaidAmountDiffersFromTotal_createsNothing() {
        PlaceOrderRequest request = guestRequest();
        givenCart(request, line(10, "100000", null, 3));
        GatewayPayment paid = new GatewayPayment("REF-1", "TXN-1", new BigDecimal("10000"));

        assertThatThrownBy(() -> orderService.placeOrder(request, PaymentMethod.VNPAY, paid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        verify(orderRepository, never()).save(any());
        verify(paymentService, never()).savePayment(any(), any());
    }

    @Test
    void placeOrder_vnpayWithoutConfirmedPayment_isRejected() {
        assertThatThrownBy(() -> orderService.placeOrder(guestRequest(), PaymentMethod.VNPAY, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- cancelOrder ----------

    @Test
    void cancelOrder_pendingOrder_cancelsPaymentAndRestocksProducts() {
        Order order = order(OrderStatus.PENDING_CONFIRMATION);
        order.setWarehouseId(3);
        order.setOrderCode("ABC");
        Payment payment = new Payment();
        Product product = new Product();
        product.setProductId(10);
        OrderDetail detail = new OrderDetail();
        detail.setProduct(product);
        detail.setQuantity(2);

        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderOrderId(ORDER_ID)).thenReturn(payment);
        when(orderDetailsRepository.findByOrderOrderId(ORDER_ID)).thenReturn(List.of(detail));

        CancelOrderRequest request = new CancelOrderRequest();
        request.setNote("Đổi ý");
        String msg = orderService.cancelOrder(ORDER_ID, request);

        assertThat(msg).isEqualTo("Hủy thành công");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getNote()).isEqualTo("Đổi ý");
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.CANCELLED);
        verify(stockService).returnSale(3, Map.of(10, 2), "ABC");
        verify(orderRepository).save(order);
    }

    @Test
    void cancelOrder_deliveredOrder_isRejected() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.DELIVERED)));

        assertThatThrownBy(() -> orderService.cancelOrder(ORDER_ID, new CancelOrderRequest()))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ORDER_NOT_CANCEL);
        verify(orderRepository, never()).save(any());
        verify(stockService, never()).returnSale(any(), any(), any());
    }

    // ---------- setStatusOrder / refundOrder ----------

    /** Chọn "Đã hủy" ở trang admin cũng phải trả hàng về kho như API huỷ. */
    @Test
    void setStatus_cancelled_restocksEvenWhenShipping() {
        Order order = soldOrder(OrderStatus.SHIPPING);
        Payment payment = new Payment();
        when(paymentRepository.findByOrderOrderId(ORDER_ID)).thenReturn(payment);

        orderService.setStatusOrder(statusRequest(OrderStatus.CANCELLED));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.CANCELLED);
        verify(stockService).returnSale(3, Map.of(10, 2), "ABC");
    }

    @Test
    void setStatus_closedOrderCannotMove() {
        for (OrderStatus closed : List.of(OrderStatus.CANCELLED, OrderStatus.DELIVERED, OrderStatus.REFUNDED)) {
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(closed)));
            for (OrderStatus next : OrderStatus.values()) {
                if (next == closed) continue;
                assertError(() -> orderService.setStatusOrder(statusRequest(next)), ErrorCode.ORDER_STATUS_NOT_ALLOWED);
            }
        }
        verify(orderRepository, never()).save(any());
        verify(stockService, never()).returnSale(any(), any(), any());
    }

    @Test
    void setStatus_sameStatusAgain_changesNothing() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.CANCELLED)));

        orderService.setStatusOrder(statusRequest(OrderStatus.CANCELLED));

        verify(stockService, never()).returnSale(any(), any(), any());
    }

    @Test
    void setStatus_refundNeedsItsOwnApi() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order(OrderStatus.SHIPPING)));
        assertError(() -> orderService.setStatusOrder(statusRequest(OrderStatus.REFUNDED)), ErrorCode.ORDER_STATUS_NOT_ALLOWED);
    }

    @Test
    void setStatus_delivered_marksPaid() {
        Order order = order(OrderStatus.SHIPPING);
        Payment payment = new Payment();
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderOrderId(ORDER_ID)).thenReturn(payment);

        orderService.setStatusOrder(statusRequest(OrderStatus.DELIVERED));

        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        verify(stockService, never()).returnSale(any(), any(), any());
    }

    @Test
    void refund_returnsSoldGoods_andKeepsTotal() {
        Order order = soldOrder(OrderStatus.DELIVERED);
        order.setTotalAmount(new BigDecimal("150000"));
        when(orderRepository.findByOrderCode("ABC")).thenReturn(order);

        orderService.refundOrder(refundRequest());

        assertThat(order.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("150000");
        verify(stockService).returnSale(3, Map.of(10, 2), "ABC");
        verify(orderDetailsRepository, never()).save(any());
    }

    @Test
    void refund_onlyDeliveredOrders() {
        when(orderRepository.findByOrderCode("ABC")).thenReturn(order(OrderStatus.SHIPPING));
        assertError(() -> orderService.refundOrder(refundRequest()), ErrorCode.ORDER_NOT_REFUNDABLE);
        verify(stockService, never()).returnSale(any(), any(), any());
    }

    private static OrderRefundRequest refundRequest() {
        OrderRefundRequest request = new OrderRefundRequest();
        request.setOrderCode("ABC");
        return request;
    }

    private static OrderStatusRequest statusRequest(OrderStatus status) {
        OrderStatusRequest request = new OrderStatusRequest();
        request.setOrderId(ORDER_ID);
        request.setStatus(status);
        return request;
    }

    /** Đơn ABC xuất 2 sản phẩm 10 từ kho 3. */
    private Order soldOrder(OrderStatus status) {
        Order order = order(status);
        order.setWarehouseId(3);
        order.setOrderCode("ABC");
        Product product = new Product();
        product.setProductId(10);
        OrderDetail detail = new OrderDetail();
        detail.setProduct(product);
        detail.setQuantity(2);
        lenient().when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));
        when(orderDetailsRepository.findByOrderOrderId(ORDER_ID)).thenReturn(List.of(detail));
        return order;
    }

    private static void assertError(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(code);
    }

    @Test
    void getOrder_missingOrder_throwsOrderNoExist() {
        when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrder(ORDER_ID))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ORDER_NO_EXIST);
    }

    // ---------- helpers ----------

    private Map<Integer, Integer> givenCart(PlaceOrderRequest request, PricedLine line) {
        Map<Integer, Integer> quantities = new TreeMap<>(Map.of(line.product().getProductId(), line.quantity()));
        when(pricingService.normalizeItems(request.getItem())).thenReturn(quantities);
        when(pricingService.priceItems(quantities)).thenReturn(new PricedCart(List.of(line), line.lineTotal()));
        return quantities;
    }

    private static PricedLine line(int productId, String price, String salePrice, int quantity) {
        Product product = new Product();
        product.setProductId(productId);
        BigDecimal unit = new BigDecimal(salePrice != null ? salePrice : price);
        return new PricedLine(product, quantity, new BigDecimal(price), unit, unit.multiply(BigDecimal.valueOf(quantity)));
    }

    private static PlaceOrderRequest guestRequest() {
        OrderUserCreateRequest guest = new OrderUserCreateRequest();
        guest.setFirstName("A");
        guest.setLastName("B");
        guest.setEmail("guest@example.com");
        guest.setPhoneNumber("0900000000");
        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setGuest(guest);
        request.setShipAddress("1 Đường X");
        request.setItem(List.of(new OrderItemRequest(10, 2)));
        return request;
    }

    private Order order(OrderStatus status) {
        Order order = new Order();
        order.setOrderId(ORDER_ID);
        order.setStatus(status);
        return order;
    }
}
