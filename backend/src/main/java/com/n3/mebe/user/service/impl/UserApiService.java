package com.n3.mebe.user.service.impl;

import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.api.LoginAccount;
import com.n3.mebe.user.api.TemporaryPassword;
import com.n3.mebe.user.api.UserApi;
import com.n3.mebe.user.api.UserCreateRequest;
import com.n3.mebe.user.api.UserInfo;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.repository.IUserRepository;
import com.n3.mebe.user.service.IPasswordService;
import com.n3.mebe.user.service.IUserAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** Đổi entity User thành dữ liệu cho module khác. Nghiệp vụ nằm ở các service bên trong. */
@Service
@RequiredArgsConstructor
public class UserApiService implements UserApi {

    private final IUserRepository userRepository;

    private final IUserAccountService accountService;

    private final IPasswordService passwordService;

    @Override
    public Optional<UserInfo> findById(int id) {
        return userRepository.findById(id).map(UserApiService::toInfo);
    }

    @Override
    public UserInfo getById(int id) {
        return findById(id).orElseThrow(() -> new AppException(ErrorCode.NO_USER_EXIST));
    }

    @Override
    public Optional<LoginAccount> findLoginAccount(String username) {
        return Optional.ofNullable(userRepository.findByUsername(username))
                .map(user -> new LoginAccount(toInfo(user), user.getPassword()));
    }

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    @Override
    public UserInfo register(UserCreateRequest request) {
        return toInfo(accountService.register(request));
    }

    @Override
    public TemporaryPassword issueTemporaryPassword(String email) {
        var issued = passwordService.issueTemporary(email);
        return new TemporaryPassword(toInfo(issued.user()), issued.raw());
    }

    private static UserInfo toInfo(User user) {
        return new UserInfo(user.getUserId(), user.getUsername(), user.getEmail(), user.getFirstName(), user.getLastName(),
                user.getPhoneNumber(), user.getRole(), user.getStatus());
    }
}
