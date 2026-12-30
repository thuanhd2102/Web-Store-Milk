package com.n3.mebe.user.service.impl;

import com.n3.mebe.user.event.PasswordChangedEvent;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.dto.request.UserCreateRequest;
import com.n3.mebe.user.dto.request.UserUpdateForAdminRequest;
import com.n3.mebe.user.dto.request.UserUpdateRequest;
import com.n3.mebe.user.event.UserAccessChangedEvent;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.repository.IUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Các luồng tài khoản dựa vào OTP / mật khẩu tạm. */
@ExtendWith(MockitoExtension.class)
class UserServiceAccountTest {

    @Mock IUserRepository users;
    @Mock StringRedisTemplate redis;
    @Mock ApplicationEventPublisher events;
    private UserService service;
    private PasswordService passwords;
    private UserAccountService accounts;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @BeforeEach
    void setUp() {
        service = new UserService(users, null, encoder, null, events);
        passwords = new PasswordService(users, encoder, redis, events);
        accounts = new UserAccountService(users, encoder, events);
    }

    @Test
    void register_isAlwaysMember_andTellsIam() {
        UserCreateRequest request = new UserCreateRequest();
        request.setEmail("a@mail.com");
        request.setPassword("secret1");

        User saved = accounts.register(request);

        verify(users).save(saved);
        assertThat(saved.getEmail()).isEqualTo("a@mail.com");
        assertThat(saved.getRole()).isEqualTo(UserRole.MEMBER);
        assertThat(encoder.matches("secret1", saved.getPassword())).isTrue();
        verify(events).publishEvent(any(UserAccessChangedEvent.class));
    }

    @Test
    void register_duplicateEmail_createsNothing() {
        UserCreateRequest request = new UserCreateRequest();
        request.setEmail("a@mail.com");
        when(users.existsByEmail("a@mail.com")).thenReturn(true);
        assertThatThrownBy(() -> accounts.register(request)).isInstanceOf(AppException.class);
        verify(users, never()).save(any());
    }

    @Test
    void tempPassword_changesOnlyWhileItsOwnersMarkerIsAlive() {
        User user = forgotUser();
        when(redis.delete("password:reset:7")).thenReturn(true);

        assertThat(passwords.changePassword(7, "1234567890", "newPass1")).contains("thành công");
        verify(events).publishEvent(new PasswordChangedEvent(7)); // auth thu hồi phiên ở mọi thiết bị
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(encoder.matches("newPass1", user.getPassword())).isTrue();
    }

    @Test
    void expiredTempPassword_isRejected() {
        forgotUser();
        assertThatThrownBy(() -> passwords.changePassword(7, "1234567890", "newPass1")).isInstanceOf(AppException.class);
    }

    @Test
    void wrongTempPassword_changesNothing_andKeepsMarker() {
        forgotUser();

        assertThatThrownBy(() -> passwords.changePassword(7, "0000000000", "newPass1")).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.OLD_PASSWORD_INCORRECT);
        verify(redis, never()).delete(any(String.class));
        verify(users, never()).save(any());
    }

    @Test
    void adminUpdate_withoutPassword_keepsOldOne() {
        User user = forgotUser();
        user.setEmail("a@mail.com");
        String hash = user.getPassword();

        for (String blank : new String[]{null, "", "  "}) {
            service.updateUserByIdForAdmin(7, adminUpdate("a@mail.com", blank));
            assertThat(user.getPassword()).isEqualTo(hash);
        }
        verifyNoInteractions(events); // không đổi email/mật khẩu thì không cần hỏi iam
    }

    @Test
    void adminUpdate_withPassword_encodesNewOne() {
        User user = forgotUser();

        service.updateUserByIdForAdmin(7, adminUpdate(null, "newPass1"));

        assertThat(encoder.matches("newPass1", user.getPassword())).isTrue();
    }

    @Test
    void changingEmailOrPassword_isRefusedWhenIamSaysNo() {
        User user = forgotUser();
        user.setEmail("a@mail.com");
        String hash = user.getPassword();
        doThrow(new AppException(ErrorCode.TARGET_HAS_MORE_ACCESS)).when(events).publishEvent(any(UserAccessChangedEvent.class));
        UserUpdateRequest selfForm = new UserUpdateRequest();
        selfForm.setEmail("hacker@mail.com");

        assertThatThrownBy(() -> service.updateUserByIdForAdmin(7, adminUpdate("a@mail.com", "newPass1"))).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.updateUserByIdForAdmin(7, adminUpdate("hacker@mail.com", null))).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.updateUserById(7, selfForm)).isInstanceOf(AppException.class);
        assertThat(user.getPassword()).isEqualTo(hash);
        assertThat(user.getEmail()).isEqualTo("a@mail.com");
        verify(users, never()).save(any());
    }

    private static UserUpdateForAdminRequest adminUpdate(String email, String password) {
        UserUpdateForAdminRequest request = new UserUpdateForAdminRequest();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private User forgotUser() {
        User user = new User();
        user.setPassword(encoder.encode("1234567890"));
        user.setStatus(UserStatus.FORGOT_PASSWORD);
        when(users.findById(7)).thenReturn(Optional.of(user));
        return user;
    }
}
