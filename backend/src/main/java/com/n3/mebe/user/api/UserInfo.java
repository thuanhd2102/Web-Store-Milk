package com.n3.mebe.user.api;

/** Những gì module khác được biết về một tài khoản. Không có mật khẩu. */
public record UserInfo(int userId, String username, String email, String firstName, String lastName, String phoneNumber,
                       UserRole role, UserStatus status) {
}
