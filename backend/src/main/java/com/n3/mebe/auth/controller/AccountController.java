package com.n3.mebe.auth.controller;

import com.n3.mebe.auth.service.AccountMailer;
import com.n3.mebe.auth.service.GuestAccountService;
import com.n3.mebe.auth.service.impl.OtpService;
import com.n3.mebe.order.dto.response.OrderContactResponse;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.shared.validation.Rules;
import com.n3.mebe.shared.web.RateLimit;
import com.n3.mebe.user.dto.request.UserCreateRequest;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.service.IUserAccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Người chưa có tài khoản tự đăng ký. Đường dẫn vẫn là /user/... vì FE đang gọi như vậy. */
@Slf4j
@RestController
@RequiredArgsConstructor
public class AccountController {

    private final IUserAccountService accountService;

    private final GuestAccountService guestAccountService;

    private final OtpService otpService;

    private final AccountMailer mailer;

    @RateLimit(name = "signup", max = 10, windowSeconds = 600)
    @PostMapping({"/api/v1/auth/signup", "/user/signup"})
    public ResponseEntity<ResponseData> register(@Valid @RequestBody UserCreateRequest request) {
        User user = accountService.register(request);
        try {
            mailer.queueWelcome(user);
        } catch (RuntimeException e) {
            // Tài khoản đã tạo xong: lỗi mail không được báo thành đăng ký thất bại
            log.warn("Không tạo được mail chào mừng cho user {}", user.getUserId(), e);
        }
        return result(true, "Đăng ký thành công");
    }

    @RateLimit(name = "otp-send", max = 5, windowSeconds = 600)
    @PostMapping({"/api/v1/auth/otp", "/user/send_otp_mail"})
    public ResponseEntity<ResponseData> sendOtp(
            @RequestParam @NotBlank(message = Rules.EMAIL_REQUIRED) @Email(message = Rules.EMAIL_MSG) String email) {
        boolean sent = guestAccountService.sendOtp(email);
        return result(sent, sent ? "Gửi mã xác minh thành công!" : "Bạn chưa từng mua hàng!");
    }

    @RateLimit(name = "otp-check", max = 20)
    @PostMapping({"/api/v1/auth/otp/verify", "/user/check_otp"})
    public ResponseEntity<String> checkOtp(@RequestParam String email, @RequestParam String otp) {
        otpService.verify(email, otp);
        return ResponseEntity.ok("Xác minh thành công");
    }

    @RateLimit(name = "signup", max = 10, windowSeconds = 600)
    @PostMapping({"/api/v1/auth/signup/guest", "/user/signup_guest"})
    public ResponseEntity<ResponseData> registerGuest(@Valid @RequestBody UserCreateRequest request) {
        guestAccountService.register(request);
        return result(true, "Đăng ký thành công");
    }

    /** Điền sẵn form đăng ký từ đơn đã đặt. Công khai, nhưng email phải vừa xác minh bằng OTP. */
    @GetMapping({"/api/v1/auth/guest-contact", "/user/check_email_guest"})
    public OrderContactResponse getGuestContact(@RequestParam String email) {
        return guestAccountService.getContact(email);
    }

    private static ResponseEntity<ResponseData> result(boolean success, String description) {
        ResponseData data = new ResponseData();
        data.setSuccess(success);
        data.setDescription(description);
        data.setStatus(success ? 200 : 400);
        return ResponseEntity.status(data.getStatus()).body(data);
    }
}
