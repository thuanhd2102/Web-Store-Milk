package com.n3.mebe.payment.service;

import com.n3.mebe.payment.dto.response.PaymentResponse;
import tools.jackson.databind.ObjectMapper;
import com.n3.mebe.payment.config.VNPayProperties;
import com.n3.mebe.payment.dto.PendingPayment;
import com.n3.mebe.payment.dto.VNPayCallback;
import com.n3.mebe.payment.util.VNPayUtils;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.idempotency.IdempotencyToken;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VNPayServiceTest {

    private static final String SECRET = "unit-test-secret";

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> values;

    private VNPayService service;

    @BeforeEach
    void setUp() {
        service = new VNPayService(redis, new VNPayProperties("TMN1", SECRET, "https://pay.test/vpcpay",
                "http://localhost:8080/order/create_vnpay", "2.1.0", "pay"), new ObjectMapper());
    }

    /** Module thanh toán không biết kiểu của đơn: giữ gì trả nấy. */
    static class Basket {
        public String address;
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }


    /** FE đọc data.url để chuyển sang trang VNPay: đổi tên trường là không thanh toán được. */
    @Test
    void paymentResponse_keepsUrlFieldName() {
        PaymentResponse response = new PaymentResponse();
        response.setUrl("https://pay.test");
        assertThat(new ObjectMapper().writeValueAsString(response)).contains("\"url\":\"https://pay.test\"");
    }

    @Test
    void verify_validSignature_readsCallback() {
        VNPayCallback callback = service.verify(signedCallback()).orElseThrow();

        assertThat(callback.txnRef()).isEqualTo("REF1");
        assertThat(callback.transactionNo()).isEqualTo("14000001");
        assertThat(callback.amount()).isEqualByComparingTo("150000");
        assertThat(callback.paid()).isTrue();
    }

    @Test
    void verify_uppercaseHash_andUnsignedExtraParams_areAccepted() {
        Map<String, String> params = signedCallback();
        params.put("vnp_SecureHash", params.get("vnp_SecureHash").toUpperCase());
        params.put("vnp_SecureHashType", "HmacSHA512");
        params.put("utm", "khong-duoc-ky");

        assertThat(service.verify(params)).isPresent();
    }

    @Test
    void verify_missingOrWrongSignature_isRejected() {
        Map<String, String> missing = signedCallback();
        missing.remove("vnp_SecureHash");
        Map<String, String> wrong = signedCallback();
        wrong.put("vnp_SecureHash", "0".repeat(128));

        assertThat(service.verify(missing)).isEmpty();
        assertThat(service.verify(wrong)).isEmpty();
        assertThat(service.verify(Map.of("vnp_ResponseCode", "00"))).isEmpty();
    }

    @Test
    void verify_anyTamperedField_isRejected() {
        for (String field : new String[]{"vnp_ResponseCode", "vnp_TransactionStatus", "vnp_Amount", "vnp_TxnRef", "vnp_OrderInfo"}) {
            Map<String, String> params = signedCallback();
            params.put(field, params.get(field) + "1");
            assertThat(service.verify(params)).as(field).isEmpty();
        }
    }

    @Test
    void verify_signedForAnotherMerchant_isRejected() {
        Map<String, String> params = callbackParams();
        params.put("vnp_TmnCode", "OTHER");
        assertThat(service.verify(sign(params))).isEmpty();
    }

    @Test
    void verify_failedPayment_isValidButNotPaid() {
        Map<String, String> cancelled = callbackParams();
        cancelled.put("vnp_ResponseCode", "24");
        cancelled.put("vnp_TransactionStatus", "02");
        Map<String, String> suspicious = callbackParams();
        suspicious.put("vnp_TransactionStatus", "07");

        assertThat(service.verify(sign(cancelled)).orElseThrow().paid()).isFalse();
        assertThat(service.verify(sign(suspicious)).orElseThrow().paid()).isFalse();
    }

    @Test
    void createPaymentUrl_isSigned_andStoresPendingOrderUnderTxnRef() throws Exception {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        when(redis.opsForValue()).thenReturn(values);
        Basket order = new Basket();
        order.address = "1 Lê Lợi";

        var response = service.createPaymentUrl(order, new BigDecimal("150000.00"), null);

        Map<String, String> params = new HashMap<>();
        UriComponentsBuilder.fromUriString(response.getUrl()).build().getQueryParams()
                .forEach((k, v) -> params.put(k, URLDecoder.decode(v.get(0), StandardCharsets.US_ASCII)));
        assertThat(params).containsEntry("vnp_Amount", "15000000").containsEntry("vnp_TxnRef", response.getPaymentID());
        String hash = params.remove("vnp_SecureHash");
        assertThat(sign(params).get("vnp_SecureHash")).isEqualTo(hash);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(values).set(org.mockito.ArgumentMatchers.eq("vnpay:pending:" + response.getPaymentID()), json.capture(), any(Duration.class));
        when(values.get("vnpay:pending:" + response.getPaymentID())).thenReturn(json.getValue());
        PendingPayment<Basket> pending = service.findPending(response.getPaymentID(), Basket.class).orElseThrow();
        assertThat(pending.amount()).isEqualByComparingTo("150000");
        assertThat(pending.order().address).isEqualTo("1 Lê Lợi");
        assertThat(pending.failure()).isNull();
    }

    @Test
    void sameIdempotencyKey_returnsFirstLink_andRejectsDifferentOrder() throws Exception {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        when(redis.opsForValue()).thenReturn(values);
        IdempotencyToken token = new IdempotencyToken("K1", "F1");
        when(values.setIfAbsent(org.mockito.ArgumentMatchers.eq("vnpay:link:K1"), any(), any(Duration.class))).thenReturn(true);

        var first = service.createPaymentUrl(new Basket(), new BigDecimal("150000"), token);

        ArgumentCaptor<String> saved = ArgumentCaptor.forClass(String.class);
        verify(values).setIfAbsent(org.mockito.ArgumentMatchers.eq("vnpay:link:K1"), saved.capture(), any(Duration.class));
        when(values.get("vnpay:link:K1")).thenReturn(saved.getValue());
        assertThat(service.findPaymentUrl(token)).contains(first);
        // Thua cuộc đua SETNX: trả link của request thắng
        when(values.setIfAbsent(org.mockito.ArgumentMatchers.eq("vnpay:link:K1"), any(), any(Duration.class))).thenReturn(false);
        assertThat(service.createPaymentUrl(new Basket(), new BigDecimal("150000"), token)).isEqualTo(first);

        assertThatThrownBy(() -> service.findPaymentUrl(new IdempotencyToken("K1", "F2")))
                .isInstanceOf(AppException.class);
    }

    private static Map<String, String> signedCallback() {
        return sign(callbackParams());
    }

    private static Map<String, String> callbackParams() {
        Map<String, String> p = new HashMap<>();
        p.put("vnp_Amount", "15000000");
        p.put("vnp_BankCode", "NCB");
        p.put("vnp_OrderInfo", "Thanh toan don hang:REF1");
        p.put("vnp_ResponseCode", "00");
        p.put("vnp_TmnCode", "TMN1");
        p.put("vnp_TransactionNo", "14000001");
        p.put("vnp_TransactionStatus", "00");
        p.put("vnp_TxnRef", "REF1");
        return p;
    }

    /** Ký độc lập với code thật, theo tài liệu VNPay 2.1.0. */
    private static Map<String, String> sign(Map<String, String> params) {
        String data = new TreeMap<>(params).entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII))
                .collect(Collectors.joining("&"));
        Map<String, String> signed = new HashMap<>(params);
        signed.put("vnp_SecureHash", VNPayUtils.hmacSHA512(SECRET, data));
        return signed;
    }
}
