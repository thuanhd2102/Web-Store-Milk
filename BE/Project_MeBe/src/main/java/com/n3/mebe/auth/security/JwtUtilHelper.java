package com.n3.mebe.auth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/**
 * Phát và kiểm tra JWT. Token chỉ chứa danh tính (subject = username, claim {@code uid}) và hạn dùng,
 * KHÔNG chứa quyền: quyền tra theo uid ở mỗi request (có cache), nên admin đổi quyền là có hiệu lực ngay.
 * Token cũ không có {@code exp} hoặc {@code uid} bị từ chối (buộc đăng nhập lại).
 */
@Component
public class JwtUtilHelper {

    public static final String CLAIM_USER_ID = "uid";

    @Value("${jwt.privateKey}")
    private String privateKey;

    @Value("${jwt.expiration-minutes:1440}")
    private long expirationMinutes = 1440;

    public record TokenClaims(int userId, String username, Instant expiresAt) {
    }

    public String generateToken(String username, int userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(username)
                .claim(CLAIM_USER_ID, userId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(expirationMinutes))))
                .signWith(key())
                .compact();
    }

    /** Claims của token hợp lệ (đúng chữ ký, còn hạn, có uid); empty nếu không. */
    public Optional<TokenClaims> parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload();
            Number uid = claims.get(CLAIM_USER_ID, Number.class);
            if (uid == null || claims.getExpiration() == null) {
                return Optional.empty();
            }
            return Optional.of(new TokenClaims(uid.intValue(), claims.getSubject(), claims.getExpiration().toInstant()));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public boolean verifyToken(String token) {
        return parse(token).isPresent();
    }

    public long getExpirationMinutes() {
        return expirationMinutes;
    }

    private SecretKey key() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(privateKey));
    }
}
