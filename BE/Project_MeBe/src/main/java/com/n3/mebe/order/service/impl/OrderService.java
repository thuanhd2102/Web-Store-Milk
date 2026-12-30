package com.n3.mebe.order.service.impl;

import com.n3.mebe.order.dto.request.UpdateOrderRequest;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.order.entity.OrderDetail;
import com.n3.mebe.order.entity.OrderStatus;
import com.n3.mebe.order.repository.IOrderDetailsRepository;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.payment.entity.Payment;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.repository.IPaymentRepository;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.payment.entity.PaymentStatus;
import lombok.RequiredArgsConstructor;


import com.n3.mebe.order.dto.request.CancelOrderRequest;
import com.n3.mebe.order.dto.request.OrderRefundRequest;
import com.n3.mebe.order.dto.request.OrderStatusRequest;
import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.dto.response.OrderUserResponse;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.idempotency.IdempotencyToken;
import com.n3.mebe.order.mapper.OrderMapper;
import com.n3.mebe.user.mapper.UserMapper;
import com.n3.mebe.order.dto.request.OrderUserCreateRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.event.OrderPlacedEvent;
import com.n3.mebe.order.service.IOrderPricingService;
import com.n3.mebe.order.service.IOrderPricingService.OrderQuote;
import com.n3.mebe.order.service.IOrderPricingService.PricedCart;
import com.n3.mebe.order.service.IOrderPricingService.PricedLine;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.payment.dto.GatewayPayment;
import com.n3.mebe.payment.service.IPaymentService;
import com.n3.mebe.inventory.service.IStockService;
import com.n3.mebe.user.service.IUserService;
import com.n3.mebe.voucher.service.IVoucherService;
import com.n3.mebe.voucher.service.VoucherDiscount;
import com.n3.mebe.shared.util.DataUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Date;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService implements IOrderService {

    // Chỉ cho phép hủy đơn hàng khi đơn đang ở các trạng thái này
    private static final Set<OrderStatus> CANCELLABLE_STATUSES =
            EnumSet.of(OrderStatus.PENDING_CONFIRMATION, OrderStatus.PROCESSING, OrderStatus.AWAITING_PAYMENT);

    private final IOrderRepository orderRepository;

    private final IOrderDetailsRepository orderDetailsRepository;

    private final IUserService userService;

    private final IStockService stockService;

    private final IOrderPricingService pricingService;

    private final IVoucherService voucherService;

    private final ApplicationEventPublisher eventPublisher;

    private final IPaymentService paymentService;

    private final IPaymentRepository paymentRepository;

    private final UserMapper userMapper;

    private final OrderMapper orderMapper;


    @Override
    public Order getOrder(int orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NO_EXIST));
    }


    private OrderUserResponse resolveOrderUser(Order order) {
        return order.getUser() != null ? userMapper.toOrderUserResponse(order.getUser()) : null;
    }

    /** Hàng của đơn về lại đúng kho đã xuất; số đã bán giảm theo. */
    private void restock(Order order) {
        Map<Integer, Integer> quantities = new TreeMap<>();
        orderDetailsRepository.findByOrderOrderId(order.getOrderId()).forEach(item ->
                quantities.merge(item.getProduct().getProductId(), item.getQuantity(), Integer::sum));
        stockService.returnSale(order.getWarehouseId(), quantities, order.getOrderCode());
    }

    private void setPaymentStatus(Order order, PaymentStatus status) {
        Payment payment = paymentRepository.findByOrderOrderId(order.getOrderId());
        // Vài đơn cũ không có dòng thanh toán
        if (payment != null) {
            payment.setPaymentStatus(status);
            paymentRepository.save(payment);
        }
    }

    /** Mọi đường huỷ đơn đều qua đây: huỷ mà không trả hàng về kho thì tồn sai. */
    private void close(Order order, OrderStatus closed) {
        restock(order);
        setPaymentStatus(order, PaymentStatus.CANCELLED);
        order.setStatus(closed);
        order.setUpdatedAt(new Date());
        orderRepository.save(order);
    }

    /**
     *  Request from Client
     *
     */

    // <editor-fold default state="collapsed" desc="Place Order">
    /**
     * Use case đặt hàng, tất cả trong MỘT transaction: tính tiền từ DB, trừ kho nguyên tử,
     * dùng lượt voucher, tạo đơn + chi tiết + payment. Lỗi ở bất kỳ bước nào thì rollback toàn bộ
     * (không còn cảnh trừ kho rồi tự cộng lại trong controller).
     * Mail xác nhận gửi qua {@link OrderPlacedEvent} SAU khi commit, nên SMTP lỗi không làm hỏng đơn.
     *
     * Với thanh toán online, chỉ gọi hàm này sau khi cổng thanh toán đã báo thành công.
     */
    @Override
    @Transactional
    public Order placeOrder(PlaceOrderRequest request, PaymentMethod paymentMethod, GatewayPayment gatewayPayment) {
        return placeOrder(request, paymentMethod, gatewayPayment, null);
    }

    @Override
    @Transactional
    public Order placeOrder(PlaceOrderRequest request, PaymentMethod paymentMethod, GatewayPayment gatewayPayment,
                            IdempotencyToken idempotency) {
        if (paymentMethod == null) {
            throw new IllegalArgumentException("paymentMethod is required");
        }
        if (paymentMethod.isOnline() != (gatewayPayment != null)) {
            throw new IllegalArgumentException("gatewayPayment is required for online payment only");
        }
        Map<Integer, Integer> quantities = pricingService.normalizeItems(request.getItem());

        Order order = new Order();
        Integer buyerId = applyBuyer(order, request);

        PricedCart cart = pricingService.priceItems(quantities);
        order.setOrderCode(newOrderCode());
        order.setWarehouseId(stockService.sellOnline(quantities, order.getOrderCode()));
        VoucherDiscount voucher = request.getVoucherId() > 0
                ? voucherService.applyForOrder(request.getVoucherId(), cart.subtotal(), buyerId)
                : null;
        OrderQuote quote = OrderPricingService.toQuote(cart, voucher);

        // Giá hoặc voucher có thể đổi trong lúc khách đang thanh toán: không ghi "đã thanh toán" cho đơn trả thiếu/thừa
        if (gatewayPayment != null && quote.total().compareTo(gatewayPayment.amount()) != 0) {
            throw new AppException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        boolean cod = paymentMethod == PaymentMethod.COD;
        order.setStatus(cod ? OrderStatus.PENDING_CONFIRMATION : OrderStatus.PROCESSING);
        order.setPaymentStatus(cod ? PaymentStatus.UNPAID : PaymentStatus.PAID);
        order.setOrderType(paymentMethod);
        order.setVoucher(voucher != null ? voucher.voucher() : null);
        order.setTotalAmount(quote.total());
        order.setShipAddress(request.getShipAddress());
        order.setNote(request.getNote());
        if (idempotency != null) {
            order.setIdempotencyKey(idempotency.key());
            order.setIdempotencyFingerprint(idempotency.fingerprint());
        }
        Date now = new Date();
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        orderRepository.save(order);

        List<OrderDetail> details = new ArrayList<>();
        for (PricedLine line : cart.lines()) {
            OrderDetail detail = new OrderDetail();
            detail.setOrder(order);
            detail.setProduct(line.product());
            detail.setQuantity(line.quantity());
            detail.setPrice(line.price());
            detail.setSalePrice(line.unitPrice());
            details.add(detail);
        }
        orderDetailsRepository.saveAll(details);
        order.setOrderDetails(details);

        paymentService.savePayment(order, gatewayPayment);
        eventPublisher.publishEvent(new OrderPlacedEvent(order.getOrderId()));
        return order;
    }

    /** Điền thông tin người mua lên đơn. Trả về userId của member, null nếu là khách vãng lai. */
    private Integer applyBuyer(Order order, PlaceOrderRequest request) {
        OrderUserCreateRequest guest = request.getGuest();
        if (guest != null) {
            order.setUser(null);
            order.setFirstName(guest.getFirstName());
            order.setLastName(guest.getLastName());
            order.setEmail(guest.getEmail());
            order.setPhoneNumber(guest.getPhoneNumber());
            return null;
        }
        User user = userService.getUserById(request.getUserId());
        order.setUser(user);
        order.setFirstName(user.getFirstName());
        order.setLastName(user.getLastName());
        order.setEmail(user.getEmail());
        order.setPhoneNumber(user.getPhoneNumber());
        return user.getUserId();
    }

    private String newOrderCode() {
        String code;
        do {
            code = DataUtils.generateCode(8);
        } while (orderRepository.existsByOrderCode(code));
        return code;
    }
    // </editor-fold>

    // <editor-fold default state="collapsed" desc="Update Orders">
    @Override
    @Transactional
    public OrderResponse updateOrder(int orId, UpdateOrderRequest request) {
        Order order = getOrder(orId);
        if (order.getStatus() == null || !order.getStatus().isOpen()) {
            throw new AppException(ErrorCode.ORDER_NOT_EDITABLE);
        }
        order.setShipAddress(request.getShipAddress());
        order.setNote(request.getNote());
        order.setUpdatedAt(new Date());
        Order saved = orderRepository.save(order);
        return orderMapper.toResponse(saved, resolveOrderUser(saved));
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="refund Orders">
    /** Khách trả lại cả đơn đã giao: hàng về kho, tổng tiền trên đơn giữ nguyên để đối soát. */
    @Override
    @Transactional
    public OrderResponse refundOrder(OrderRefundRequest request) {
        Order order = orderRepository.findByOrderCode(request.getOrderCode());
        if (order == null) {
            throw new AppException(ErrorCode.ORDER_NO_EXIST);
        }
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new AppException(ErrorCode.ORDER_NOT_REFUNDABLE);
        }
        order.setPaymentStatus(PaymentStatus.CANCELLED);
        order.setNote(request.getNote());
        close(order, OrderStatus.REFUNDED);
        return orderMapper.toResponse(order, resolveOrderUser(order));
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Cancel Order">
    /** Khách tự huỷ, chỉ khi hàng chưa giao đi. */
    @Override
    @Transactional
    public String cancelOrder(int orderId, CancelOrderRequest request) {
        Order order = getOrder(orderId);
        if (!CANCELLABLE_STATUSES.contains(order.getStatus())) {
            throw new AppException(ErrorCode.ORDER_NOT_CANCEL);
        }
        order.setNote(request.getNote());
        close(order, OrderStatus.CANCELLED);
        return "Hủy thành công";
    }
    // </editor-fold>

    // <editor-fold default state="collapsed" desc="set Status Order">
    @Override
    @Transactional
    public String setStatusOrder(OrderStatusRequest request) {
        Order order = getOrder(request.getOrderId());
        OrderStatus next = request.getStatus();
        if (order.getStatus() != next) {
            if (order.getStatus() == null || !order.getStatus().canChangeTo(next)) {
                throw new AppException(ErrorCode.ORDER_STATUS_NOT_ALLOWED);
            }
            if (next == OrderStatus.CANCELLED) {
                close(order, next);
            } else {
                if (next == OrderStatus.DELIVERED) {
                    // Giao xong nghĩa là đã thu tiền (COD)
                    order.setPaymentStatus(PaymentStatus.PAID);
                    setPaymentStatus(order, PaymentStatus.PAID);
                }
                order.setStatus(next);
                order.setUpdatedAt(new Date());
                orderRepository.save(order);
            }
        }
        return "Update status " + next.getLabel() + " thành công";
    }// </editor-fold>




    /**
     *  Response from Client
     *
     */

    // <editor-fold default state="collapsed" desc="Get List Orders">
    @Override
    public List<OrderResponse> getOrdersList() {
        List<Order> list = orderRepository.findAll();
        List<OrderResponse> orderResponseList = new ArrayList<>();
        for (Order order : list) {
            orderResponseList.add(orderMapper.toResponse(order, resolveOrderUser(order)));
        }
        return orderResponseList;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get List Orders Email">
    @Override
    public List<OrderResponse> getOrdersListEmail(String email) {
        List<Order> list = orderRepository.findByUserEmail(email);
        List<OrderResponse> orderResponseList = new ArrayList<>();
        for (Order order : list) {
            orderResponseList.add(orderMapper.toResponse(order, resolveOrderUser(order)));
        }
        return orderResponseList;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get List Orders Phone">
    @Override
    public List<OrderResponse> getOrdersListPhone(String phone) {
        return orderRepository.findByUserPhoneNumber(phone)
                .stream()
                .map(order -> orderMapper.toResponse(order, resolveOrderUser(order)))
                .toList(); // Dùng .collect(Collectors.toList()) nếu bạn đang dùng Java bản cũ hơn 16
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get Order by orderId">
    @Override
    public OrderResponse getOrderResponse(int orId) {
        Order order = getOrder(orId);
        return orderMapper.toResponse(order, resolveOrderUser(order));
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Get Order Code Response">
    @Override
    public OrderResponse getOrderCodeResponse(String code) {
        if(!orderRepository.existsByOrderCode(code)){
            throw new AppException(ErrorCode.ORDER_NO_EXIST);
        }
        Order order = orderRepository.findByOrderCode(code);
        return orderMapper.toResponse(order, resolveOrderUser(order));
    }// </editor-fold>


}
