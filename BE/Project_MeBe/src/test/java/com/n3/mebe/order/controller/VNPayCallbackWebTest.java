package com.n3.mebe.order.controller;

import com.n3.mebe.auth.security.CustomFilterSecurity;
import com.n3.mebe.auth.security.CustomUserDetailService;
import com.n3.mebe.auth.security.JwtUtilHelper;
import com.n3.mebe.order.service.IOrderDetailsService;
import com.n3.mebe.order.service.IOrderPricingService;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.order.service.impl.VNPayCheckoutService;
import com.n3.mebe.order.service.impl.VNPayCheckoutService.Result;
import com.n3.mebe.order.service.impl.VNPayCheckoutService.Status;
import com.n3.mebe.payment.controller.VnpayController;
import com.n3.mebe.payment.service.impl.VNPayService;
import com.n3.mebe.shared.security.AccessGuard;
import com.n3.mebe.shared.security.AuthorityResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** VNPay gọi về không có JWT: hai URL callback phải mở, phần còn lại của /order và /api/payment vẫn khoá. */
@WebMvcTest(controllers = {OrderController.class, VnpayController.class})
@Import({CustomFilterSecurity.class, JwtUtilHelper.class, AccessGuard.class})
@TestPropertySource(properties = {
        "jwt.privateKey=dGVzdC1rZXktdGVzdC1rZXktdGVzdC1rZXktdGVzdC1rZXk=",
        "app.frontend-url=http://fe.test"})
class VNPayCallbackWebTest {

    @Autowired MockMvc mvc;

    @MockitoBean VNPayCheckoutService checkout;
    @MockitoBean com.n3.mebe.order.service.impl.CodCheckoutService codCheckout;
    @MockitoBean com.n3.mebe.shared.idempotency.IdempotencyTokenFactory idempotency;
    @MockitoBean VNPayService vnPayService;
    @MockitoBean IOrderService orderService;
    @MockitoBean IOrderDetailsService orderDetailsService;
    @MockitoBean IOrderPricingService pricingService;
    @MockitoBean AuthorityResolver authorityResolver;
    @MockitoBean CustomUserDetailService userDetailService;
    @MockitoBean org.springframework.data.redis.core.StringRedisTemplate redis;

    @org.junit.jupiter.api.BeforeEach
    @SuppressWarnings("unchecked")
    void redisForRateLimit() {
        when(redis.opsForValue()).thenReturn(org.mockito.Mockito.mock(org.springframework.data.redis.core.ValueOperations.class));
    }

    @Test
    void checkout_isRateLimited() throws Exception {
        when(redis.opsForValue().increment(any())).thenReturn(21L);
        mvc.perform(post("/order/create_cod").contentType(MediaType.APPLICATION_JSON).content(GUEST + ITEMS))
                .andExpect(status().isTooManyRequests());
    }

    @ParameterizedTest
    @CsvSource({"CONFIRMED,00", "NOT_PAID,00", "REFUND_REQUIRED,00", "ALREADY_CONFIRMED,02", "NOT_FOUND,01",
            "INVALID_AMOUNT,04", "INVALID_SIGNATURE,97"})
    void ipn_isPublic_andAnswersInVnpayFormat(Status result, String rspCode) throws Exception {
        when(checkout.confirm(any())).thenReturn(new Result(result, "x"));
        // strict: không được bọc trong ApiResponse
        mvc.perform(get("/api/payment/vnpay_ipn?vnp_TxnRef=R"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(org.hamcrest.Matchers.startsWith("{\"RspCode\":\"" + rspCode + "\",\"Message\":")));
    }

    @Test
    void ipn_unexpectedError_asksVnpayToRetry() throws Exception {
        when(checkout.confirm(any())).thenThrow(new IllegalStateException("db"));
        mvc.perform(get("/api/payment/vnpay_ipn")).andExpect(status().isOk())
                .andExpect(content().json("{\"RspCode\":\"99\"}"));
    }

    @Test
    void returnUrl_isPublic_andRedirectsToFrontend() throws Exception {
        when(checkout.confirm(any())).thenReturn(new Result(Status.ALREADY_CONFIRMED, null));
        mvc.perform(get("/order/create_vnpay")).andExpect(redirectedUrl("http://fe.test/order-success"));

        when(checkout.confirm(any())).thenReturn(new Result(Status.INVALID_SIGNATURE, "Invalid payment signature"));
        mvc.perform(get("/order/create_vnpay"))
                .andExpect(redirectedUrl("http://fe.test/order-error?message=Invalid+payment+signature"));
    }

    @Test
    void otherOrderAndPaymentEndpoints_stillNeedLogin() throws Exception {
        mvc.perform(get("/order/list")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payment/payment_info")).andExpect(status().isUnauthorized());
    }

    private static final String ITEMS = "\"shipAddress\":\"1 Lê Lợi\",\"voucherId\":null,\"item\":[{\"productId\":1,\"quantity\":1}]}";
    private static final String GUEST = "{\"userId\":null,\"guest\":{\"firstName\":\"A\",\"lastName\":\"B\",\"email\":\"a@b.vn\",\"phoneNumber\":\"0900000000\"},";

    @ParameterizedTest
    @ValueSource(strings = {"/order/create_cod", "/api/payment/create"})
    void guestCanCheckout_withoutLogin(String url) throws Exception {
        when(codCheckout.place(any(), any())).thenReturn(new com.n3.mebe.order.entity.Order());
        when(pricingService.quote(any(), any())).thenReturn(new IOrderPricingService.OrderQuote(null, null, null, null));
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(GUEST + ITEMS)).andExpect(status().isOk());
    }

    /** Không đăng nhập mà đặt đơn dưới tên member (userId của người khác). */
    @ParameterizedTest
    @ValueSource(strings = {"/order/create_cod", "/api/payment/create"})
    void memberOrder_needsLogin(String url) throws Exception {
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"userId\":5," + ITEMS))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/order/create_cod", "/api/payment/create"})
    void guestWithoutContact_isRejected(String url) throws Exception {
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"guest\":{}," + ITEMS))
                .andExpect(status().isBadRequest());
    }
}
