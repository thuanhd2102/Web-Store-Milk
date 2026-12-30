package com.n3.mebe.user.service;

import com.n3.mebe.user.entity.User;

public interface IPasswordService {

    /** @param raw mật khẩu tạm chưa mã hoá, chỉ để gửi cho chủ tài khoản */
    record TemporaryPassword(User user, String raw) {
    }

    String changePassword(int userId, String oldPassword, String newPassword);

    /** Thay mật khẩu bằng một mật khẩu tạm có hạn. Gọi trong transaction gửi mail: mail lỗi thì mật khẩu cũ còn nguyên. */
    TemporaryPassword issueTemporary(String email);
}
