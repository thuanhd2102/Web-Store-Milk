package com.n3.mebe.user.api;

import java.util.Optional;

/** Cửa vào module user cho các module khác. */
public interface UserApi {

    Optional<UserInfo> findById(int id);

    /** @throws com.n3.mebe.shared.exception.AppException NO_USER_EXIST */
    UserInfo getById(int id);

    Optional<LoginAccount> findLoginAccount(String username);

    boolean existsByEmail(String email);

    /** Khách tự đăng ký: luôn là member. */
    UserInfo register(UserCreateRequest request);

    /** Thay mật khẩu bằng một mật khẩu tạm có hạn. Gọi trong transaction gửi mail: mail lỗi thì mật khẩu cũ còn nguyên. */
    TemporaryPassword issueTemporaryPassword(String email);
}
