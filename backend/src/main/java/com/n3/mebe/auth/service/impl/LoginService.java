package com.n3.mebe.auth.service.impl;

import com.n3.mebe.auth.dto.AuthSession;
import com.n3.mebe.auth.dto.LoginResponse;
import com.n3.mebe.auth.security.JwtUtilHelper;
import com.n3.mebe.auth.service.ILoginService;
import com.n3.mebe.auth.service.RefreshTokenService;
import com.n3.mebe.auth.service.RefreshTokenService.IssuedToken;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginService implements ILoginService {

    private final IUserService userService;

    private final PasswordEncoder passwordEncoder;

    private final JwtUtilHelper jwtUtilHelper;

    private final RefreshTokenService refreshTokens;

    @Override
    public AuthSession login(String username, String password) {
        // Sai tên và sai mật khẩu cùng một thông báo, không lộ tên nào tồn tại
        User user = userService.findByUsername(username)
                .orElseThrow(() -> new AppException(ErrorCode.LOGIN_FAILED));
        if (user.getStatus() == UserStatus.BANNED) {
            throw new AppException(ErrorCode.BAN_ACCOUNT);
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new AppException(ErrorCode.LOGIN_FAILED);
        }
        return session(user, refreshTokens.issue(user.getUserId()));
    }

    // Tài khoản bị khoá hay đổi mật khẩu thì phiên đã bị SessionRevokeListener thu hồi, không cần kiểm tra lại ở đây
    @Override
    public AuthSession refresh(String refreshToken) {
        IssuedToken issued = refreshTokens.rotate(refreshToken);
        return session(userService.getUserById(issued.userId()), issued);
    }

    @Override
    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken);
    }

    private AuthSession session(User user, IssuedToken refresh) {
        String role = user.getRole() != null ? user.getRole().getLabel() : null;
        String jwt = jwtUtilHelper.generateToken(user.getUsername(), user.getUserId());
        return new AuthSession(new LoginResponse(jwt, role), refresh.raw(), refresh.maxAge());
    }
}
