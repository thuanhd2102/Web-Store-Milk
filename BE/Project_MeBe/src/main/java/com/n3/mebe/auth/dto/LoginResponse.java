package com.n3.mebe.auth.dto;

/** @param role nhãn role gốc (admin, staff, member...), FE dùng để chọn trang sau khi đăng nhập */
public record LoginResponse(String token, String role) {
}
