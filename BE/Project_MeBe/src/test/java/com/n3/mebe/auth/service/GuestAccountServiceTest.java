package com.n3.mebe.auth.service;

import com.n3.mebe.auth.service.impl.OtpService;
import com.n3.mebe.order.dto.response.OrderContactResponse;
import com.n3.mebe.order.service.IOrderQueryService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.dto.request.UserCreateRequest;
import com.n3.mebe.user.service.IUserAccountService;
import com.n3.mebe.user.service.IUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GuestAccountServiceTest {

    private static final String EMAIL = "a@mail.com";

    @Mock IUserService users;
    @Mock IUserAccountService accounts;
    @Mock IOrderQueryService orders;
    @Mock OtpService otp;
    @Mock AccountMailer mailer;
    @InjectMocks GuestAccountService service;

    private final UserCreateRequest request = new UserCreateRequest();

    @Test
    void register_needsVerifiedEmail_thenUsesItUp() {
        request.setEmail(EMAIL);
        service.register(request);
        verify(otp).requireVerified(EMAIL);
        verify(accounts).register(request);
        verify(otp).clearVerified(EMAIL);
    }

    @Test
    void unverifiedEmail_cannotRegister_norReadContact() {
        request.setEmail(EMAIL);
        doThrow(new AppException(ErrorCode.EMAIL_NOT_VERIFIED)).when(otp).requireVerified(EMAIL);
        assertThatThrownBy(() -> service.register(request)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.getContact(EMAIL)).isInstanceOf(AppException.class);
        verifyNoInteractions(orders, accounts);
    }

    @Test
    void sendOtp_mailFails_dropsCodeSoGuestCanRetry() {
        when(orders.findFirstContact(EMAIL)).thenReturn(Optional.of(new OrderContactResponse("A", "B", EMAIL, "09")));
        when(otp.issue(EMAIL)).thenReturn("123456");
        doThrow(new AppException(ErrorCode.MAIL_SEND_FAILED)).when(mailer).sendOtp(EMAIL, "123456");
        assertThatThrownBy(() -> service.sendOtp(EMAIL)).isInstanceOf(AppException.class);
        verify(otp).discard(EMAIL);
    }

    @Test
    void sendOtp_neverBought_sendsNothing() {
        when(orders.findFirstContact(EMAIL)).thenReturn(Optional.empty());
        assertThat(service.sendOtp(EMAIL)).isFalse();
        verifyNoInteractions(otp, mailer);
    }
}
