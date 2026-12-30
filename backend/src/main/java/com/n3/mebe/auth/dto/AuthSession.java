package com.n3.mebe.auth.dto;

import java.time.Duration;

/**
 * Kết quả đăng nhập hoặc làm mới phiên. refreshToken chỉ được đi ra ngoài qua cookie HttpOnly, không nằm trong JSON.
 */
public record AuthSession(LoginResponse response, String refreshToken, Duration refreshMaxAge) {
}
