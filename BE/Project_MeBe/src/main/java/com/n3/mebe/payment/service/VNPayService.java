package com.n3.mebe.payment.service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.n3.mebe.payment.config.VNPayProperties;
import com.n3.mebe.payment.dto.PendingPayment;
import com.n3.mebe.payment.dto.VNPayCallback;
import com.n3.mebe.payment.dto.response.PaymentResponse;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.util.VNPayUtils;
import com.n3.mebe.shared.idempotency.IdempotencyToken;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Giao tiếp với VNPay: tạo link thanh toán, kiểm tra chữ ký dữ liệu trả về, giữ đơn đang chờ thanh toán. */
@Service
@RequiredArgsConstructor
public class VNPayService {

    private static final String PENDING_KEY = "vnpay:pending:";
    private static final String LINK_KEY = "vnpay:link:";
    private static final String SUCCESS_CODE = "00";
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter VNP_DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Duration LINK_TTL = Duration.ofMinutes(15);
    /** Lâu hơn hạn của link: khách có thể trả tiền ở phút cuối, và VNPay gọi lại IPN nhiều lần. */
    private static final Duration PENDING_TTL = Duration.ofHours(2);

    /** Link đã trả cho một Idempotency-Key. */
    private record SavedLink(String fingerprint, PaymentResponse response) {
    }

    private final StringRedisTemplate redisTemplate;

    private final VNPayProperties vnPayProperties;

    private final ObjectMapper objectMapper;

    /** Link đã tạo với cùng khoá, còn hạn. Cùng khoá mà nội dung đơn khác: IDEMPOTENCY_KEY_REUSED. */
    public Optional<PaymentResponse> findPaymentUrl(IdempotencyToken token) {
        String json = redisTemplate.opsForValue().get(LINK_KEY + token.key());
        if (json == null) {
            return Optional.empty();
        }
        try {
            SavedLink saved = objectMapper.readValue(json, SavedLink.class);
            token.requireSameRequest(saved.fingerprint());
            return Optional.of(saved.response());
        } catch (JacksonException e) {
            throw new IllegalStateException("Không đọc được link thanh toán đã lưu", e);
        }
    }

    /**
     * @param order       đơn khách đang đặt, giữ nguyên vẹn để tạo đơn sau khi trả tiền; module này không đọc nội dung
     * @param totalAmount do server tính (IOrderPricingService), không lấy từ client
     * @param idempotency null nếu client không gửi khoá
     */
    public PaymentResponse createPaymentUrl(Object order, BigDecimal totalAmount,
                                            IdempotencyToken idempotency) throws JacksonException {
        ZonedDateTime now = ZonedDateTime.now(VN_ZONE);
        // Có ngày giờ để không bao giờ trùng mã của giao dịch cũ (mã này unique trong DB)
        String txnRef = now.format(VNP_DATE) + VNPayUtils.getRandomNumber(8);

        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", vnPayProperties.version());
        params.put("vnp_Command", vnPayProperties.command());
        params.put("vnp_TmnCode", vnPayProperties.tmnCode());
        params.put("vnp_Amount", String.valueOf(toVnpAmount(totalAmount)));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_BankCode", "NCB");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", "Thanh toan don hang:" + txnRef);
        params.put("vnp_OrderType", PaymentMethod.VNPAY.getLabel());
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", vnPayProperties.returnUrl());
        params.put("vnp_IpAddr", VNPayUtils.getIpAddress());
        params.put("vnp_CreateDate", now.format(VNP_DATE));
        params.put("vnp_ExpireDate", now.plus(LINK_TTL).format(VNP_DATE));

        savePending(txnRef, new PendingPayment<>(order, totalAmount, null));

        String query = canonicalQuery(params);
        PaymentResponse response = new PaymentResponse();
        response.setStatus("OK");
        response.setMessage("Successfully created payment");
        response.setUrl(vnPayProperties.payUrl() + "?" + query + "&vnp_SecureHash=" + sign(query));
        response.setPaymentID(txnRef);
        if (idempotency != null) {
            String saved = objectMapper.writeValueAsString(new SavedLink(idempotency.fingerprint(), response));
            // SETNX: 2 request cùng lúc thì chỉ link lưu trước được dùng, link kia không ai nhận nên tự hết hạn
            if (!Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(LINK_KEY + idempotency.key(), saved, LINK_TTL))) {
                return findPaymentUrl(idempotency).orElse(response);
            }
        }
        return response;
    }

    /**
     * Kiểm tra chữ ký rồi mới đọc nội dung. Rỗng nếu chữ ký sai/thiếu, sai mã website hoặc thiếu dữ liệu:
     * khi đó KHÔNG được tin bất kỳ tham số nào trong request.
     */
    public Optional<VNPayCallback> verify(Map<String, String> requestParams) {
        String received = requestParams.get("vnp_SecureHash");
        if (received == null || received.isBlank()) {
            return Optional.empty();
        }
        // VNPay chỉ ký các tham số vnp_*; tham số khác trên URL không được bảo vệ nên không bao giờ dùng tới
        Map<String, String> signed = new TreeMap<>();
        requestParams.forEach((name, value) -> {
            if (name.startsWith("vnp_") && !name.equals("vnp_SecureHash") && !name.equals("vnp_SecureHashType")
                    && value != null && !value.isEmpty()) {
                signed.put(name, value);
            }
        });
        // MessageDigest.isEqual: so sánh thời gian cố định, không lộ dần chữ ký đúng qua thời gian phản hồi
        String expected = sign(canonicalQuery(signed));
        if (expected.isEmpty() || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                received.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }

        String txnRef = signed.get("vnp_TxnRef");
        if (txnRef == null || !vnPayProperties.tmnCode().equals(signed.get("vnp_TmnCode"))) {
            return Optional.empty();
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(signed.getOrDefault("vnp_Amount", "")).movePointLeft(2);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        String responseCode = signed.get("vnp_ResponseCode");
        boolean paid = SUCCESS_CODE.equals(responseCode) && SUCCESS_CODE.equals(signed.get("vnp_TransactionStatus"));
        return Optional.of(new VNPayCallback(txnRef, signed.get("vnp_TransactionNo"), amount, paid, responseCode));
    }

    /** @param orderType kiểu của đơn đã đưa vào createPaymentUrl */
    public <T> Optional<PendingPayment<T>> findPending(String txnRef, Class<T> orderType) {
        String json = redisTemplate.opsForValue().get(PENDING_KEY + txnRef);
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json,
                    objectMapper.getTypeFactory().constructParametricType(PendingPayment.class, orderType)));
        } catch (JacksonException e) {
            throw new IllegalStateException("Không đọc được đơn chờ thanh toán " + txnRef, e);
        }
    }

    public void markFailed(String txnRef, PendingPayment<?> pending, String reason) {
        try {
            savePending(txnRef, pending.failed(reason));
        } catch (JacksonException e) {
            throw new IllegalStateException("Không lưu được trạng thái thanh toán " + txnRef, e);
        }
    }

    public void removePending(String txnRef) {
        redisTemplate.delete(PENDING_KEY + txnRef);
    }

    private void savePending(String txnRef, PendingPayment<?> pending) throws JacksonException {
        redisTemplate.opsForValue().set(PENDING_KEY + txnRef, objectMapper.writeValueAsString(pending), PENDING_TTL);
    }

    private String sign(String data) {
        return VNPayUtils.hmacSHA512(vnPayProperties.secretKey(), data);
    }

    /** Tham số sắp theo tên, giá trị URL-encode: vừa là query string, vừa là dữ liệu để ký (chuẩn VNPay 2.1.0). */
    private static String canonicalQuery(Map<String, String> sortedParams) {
        return sortedParams.entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII))
                .collect(Collectors.joining("&"));
    }

    /** VNPay nhận số tiền nhân 100: 10.000đ -> 1000000. */
    private static long toVnpAmount(BigDecimal amount) {
        return amount.movePointRight(2).longValueExact();
    }
}
