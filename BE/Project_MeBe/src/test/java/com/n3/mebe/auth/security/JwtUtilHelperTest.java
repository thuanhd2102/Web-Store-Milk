package com.n3.mebe.auth.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtUtilHelperTest {

    private JwtUtilHelper jwtUtilHelper;
    private String key;

    @BeforeEach
    void setUp() {
        jwtUtilHelper = new JwtUtilHelper();
        key = Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded());
        ReflectionTestUtils.setField(jwtUtilHelper, "privateKey", key);
    }

    @Test
    void generatedToken_carriesUserIdAndExpiry() {
        String token = jwtUtilHelper.generateToken("admin", 7);

        var claims = jwtUtilHelper.parse(token).orElseThrow();
        assertThat(claims.userId()).isEqualTo(7);
        assertThat(claims.username()).isEqualTo("admin");
        assertThat(claims.expiresAt()).isAfter(Instant.now());
    }

    @Test
    void tamperedToken_isInvalid() {
        String token = jwtUtilHelper.generateToken("admin", 1);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        assertThat(jwtUtilHelper.verifyToken(tampered)).isFalse();
    }

    @Test
    void garbage_isInvalid() {
        assertThat(jwtUtilHelper.verifyToken("not-a-jwt")).isFalse();
    }

    @Test
    void expiredToken_isInvalid() {
        String token = Jwts.builder().subject("admin").claim("uid", 1)
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(key))).compact();

        assertThat(jwtUtilHelper.verifyToken(token)).isFalse();
    }

    @Test
    void legacyTokenWithoutExpiryOrUid_isRejected() {
        // Token kiểu cũ: chỉ có subject, không hết hạn -> phải đăng nhập lại
        String legacy = Jwts.builder().subject("admin")
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(key))).compact();

        assertThat(jwtUtilHelper.verifyToken(legacy)).isFalse();
    }
}
