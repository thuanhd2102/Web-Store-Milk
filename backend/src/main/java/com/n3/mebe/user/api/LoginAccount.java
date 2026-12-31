package com.n3.mebe.user.api;

/** Dữ liệu để kiểm tra đăng nhập, chỉ dành cho module auth. */
public record LoginAccount(UserInfo user, String passwordHash) {

    /** Bản mặc định của record in ra mọi trường, lỡ ghi log là lộ. */
    @Override
    public String toString() {
        return "LoginAccount[userId=" + user.userId() + "]";
    }
}
