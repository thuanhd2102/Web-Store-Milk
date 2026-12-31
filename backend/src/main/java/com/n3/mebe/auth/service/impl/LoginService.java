package com.n3.mebe.auth.service.impl;

import com.n3.mebe.user.api.UserInfo;
import com.n3.mebe.user.api.UserApi;
import com.n3.mebe.user.api.LoginAccount;
import com.n3.mebe.auth.dto.AuthSession;
import com.n3.mebe.auth.dto.LoginResponse;
import com.n3.mebe.auth.security.JwtUtilHelper;
import com.n3.mebe.auth.service.ILoginService;
import com.n3.mebe.auth.service.RefreshTokenService;
import com.n3.mebe.auth.service.RefreshTokenService.IssuedToken;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.api.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginService implements ILoginService {

    private final UserApi userApi;

    private final PasswordEncoder passwordEncoder;

    private final JwtUtilHelper jwtUtilHelper;

    private final RefreshTokenService refreshTokens;

    @Override
    public AuthSession login(String username, String password) {
        // Sai tên và sai mật khẩu cùng một thông báo, không lộ tên nào tồn tại
        LoginAccount account = userApi.findLoginAccount(username)
                .orElseThrow(() -> new AppException(ErrorCode.LOGIN_FAILED));
        if (account.user().status() == UserStatus.BANNED) {
            throw new AppException(ErrorCode.BAN_ACCOUNT);
        }
        if (!passwordEncoder.matches(password, account.passwordHash())) {
            throw new AppException(ErrorCode.LOGIN_FAILED);
        }
        return session(account.user(), refreshTokens.issue(account.user().userId()));
    }

    // Tài khoản bị khoá hay đổi mật khẩu thì phiên đã bị SessionRevokeListener thu hồi, không cần kiểm tra lại ở đây
    @Override
    public AuthSession refresh(String refreshToken) {
        IssuedToken issued = refreshTokens.rotate(refreshToken);
        return session(userApi.getById(issued.userId()), issued);
    }

    @Override
    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken);
    }

    private AuthSession session(UserInfo user, IssuedToken refresh) {
        String role = user.role() != null ? user.role().getLabel() : null;
        String jwt = jwtUtilHelper.generateToken(user.username(), user.userId());
        return new AuthSession(new LoginResponse(jwt, role), refresh.raw(), refresh.maxAge());
    }
}
