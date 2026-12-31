package com.n3.mebe.auth.service;

import com.n3.mebe.order.api.OrderApi;
import com.n3.mebe.user.api.UserApi;
import com.n3.mebe.auth.service.impl.OtpService;
import com.n3.mebe.order.api.OrderContactResponse;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.api.UserCreateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Khách từng mua hàng không đăng nhập muốn lập tài khoản: phải chứng minh email là của mình bằng OTP. */
@Service
@RequiredArgsConstructor
public class GuestAccountService {

    private final UserApi userApi;

    private final OrderApi orderApi;

    private final OtpService otpService;

    private final AccountMailer mailer;

    /** @return false nếu email chưa từng mua hàng */
    public boolean sendOtp(String email) {
        if (userApi.existsByEmail(email)) {
            throw new AppException(ErrorCode.EMAIL_HAVE_ACCOUNT);
        }
        OrderContactResponse contact = orderApi.findFirstContact(email).orElse(null);
        if (contact == null) {
            return false;
        }
        String otp = otpService.issue(email);
        try {
            mailer.sendOtp(contact.email(), otp);
        } catch (RuntimeException e) {
            otpService.discard(email); // để khách xin lại được ngay
            throw e;
        }
        return true;
    }

    /** Tên, số điện thoại của khách: chỉ trả cho người đã xác minh email bằng OTP. */
    public OrderContactResponse getContact(String email) {
        otpService.requireVerified(email);
        return orderApi.findFirstContact(email)
                .orElseThrow(() -> new AppException(ErrorCode.EMAIL_NO_EXIST));
    }

    public void register(UserCreateRequest request) {
        otpService.requireVerified(request.getEmail());
        userApi.register(request);
        otpService.clearVerified(request.getEmail());
    }
}
