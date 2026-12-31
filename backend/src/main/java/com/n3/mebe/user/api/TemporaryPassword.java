package com.n3.mebe.user.api;

/** @param raw mật khẩu tạm chưa mã hoá, chỉ để gửi cho chủ tài khoản */
public record TemporaryPassword(UserInfo user, String raw) {

    @Override
    public String toString() {
        return "TemporaryPassword[userId=" + user.userId() + "]";
    }
}
