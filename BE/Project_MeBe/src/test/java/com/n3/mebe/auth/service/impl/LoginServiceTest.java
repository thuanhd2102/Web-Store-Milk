package com.n3.mebe.auth.service.impl;

import java.time.Duration;
import com.n3.mebe.auth.service.RefreshTokenService;
import com.n3.mebe.auth.dto.LoginResponse;
import com.n3.mebe.auth.security.JwtUtilHelper;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.service.IUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    @Mock IUserService users;
    @Mock JwtUtilHelper jwt;
    @Mock RefreshTokenService refreshTokens;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final User user = new User();
    private LoginService service;

    @BeforeEach
    void setUp() {
        service = new LoginService(users, encoder, jwt, refreshTokens);
        user.setUserId(7);
        user.setUsername("an");
        user.setRole(UserRole.MEMBER);
        user.setStatus(UserStatus.ACTIVE);
        user.setPassword(encoder.encode("dung"));
        lenient().when(users.findByUsername("an")).thenReturn(Optional.of(user));
    }

    @Test
    void rightPassword_returnsTokenAndRole() {
        when(jwt.generateToken("an", 7)).thenReturn("jwt");
        when(refreshTokens.issue(7)).thenReturn(new RefreshTokenService.IssuedToken(7, "refresh", Duration.ofDays(30)));
        assertThat(service.login("an", "dung").response()).isEqualTo(new LoginResponse("jwt", "member"));
        assertThat(service.login("an", "dung").refreshToken()).isEqualTo("refresh");
    }

    @Test
    void unknownUserAndWrongPassword_lookTheSame() {
        assertError("la", "dung", ErrorCode.LOGIN_FAILED);
        assertError("an", "sai", ErrorCode.LOGIN_FAILED);
    }

    @Test
    void bannedUser_isRefusedEvenWithRightPassword() {
        user.setStatus(UserStatus.BANNED);
        assertError("an", "dung", ErrorCode.BAN_ACCOUNT);
    }

    private void assertError(String username, String password, ErrorCode code) {
        assertThatThrownBy(() -> service.login(username, password)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(code);
    }
}
