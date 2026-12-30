package com.n3.mebe.auth.security;

import tools.jackson.databind.ObjectMapper;
import com.n3.mebe.shared.dto.ApiResponse;
import com.n3.mebe.shared.exception.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Hai lớp kiểm tra:
 * <ol>
 *   <li>URL (ở đây): chỉ quyết định "có cần đăng nhập không". Mặc định mọi thứ cần đăng nhập.</li>
 *   <li>Method ({@code @PreAuthorize} trên controller): quyết định "cần quyền gì", theo permission
 *       (vd {@code hasAuthority('product:create')}), không bao giờ theo tên role.</li>
 * </ol>
 * Thêm endpoint mới: chỉ cần {@code @PreAuthorize} trên method, không sửa file này
 * (trừ khi endpoint phải mở công khai). Test {@code EndpointSecurityCoverageTest} bắt endpoint ghi dữ liệu
 * nào quên gắn quyền.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class CustomFilterSecurity {

    /** Ai cũng gọi được, mọi method. */
    static final String[] PUBLIC_ENDPOINTS = {
            "/login/**",
            "/api/v1/auth/**",
            "/forgot_password/**",
            "/signingoogle",
            "/oauth2/**",
            "/error"
    };

    /** Chỉ GET là công khai (xem sản phẩm, danh mục, voucher; VNPay gọi về). Tạo/sửa/xoá cần đăng nhập + quyền. */
    static final String[] PUBLIC_GET_ENDPOINTS = {
            // Chỉ trả UP/DOWN, không có chi tiết
            "/actuator/health/**",
            // Tài liệu API: 404 khi API_DOCS_ENABLED không bật
            "/v3/api-docs/**",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/api/v1/categories/**",
            "/api/v1/sub-categories/**",
            "/api/v1/products/**",
            "/api/v1/vouchers/**",
            // Đường dẫn cũ của bốn nhóm trên
            "/category/**",
            "/sub_category/**",
            "/product/**",
            "/voucher/**",
            // VNPay gọi về, không có JWT: xác thực bằng chữ ký vnp_SecureHash
            "/order/create_vnpay",
            "/api/payment/vnpay_ipn",
            // Trang đăng ký: service bắt buộc email đã xác minh OTP
            "/user/check_email_guest"
    };

    /**
     * Đăng ký tài khoản và đặt hàng: người chưa đăng nhập phải gọi được. /user/admin/signup KHÔNG nằm ở đây.
     * Hai API đặt hàng vẫn có @PreAuthorize: chưa đăng nhập chỉ đặt được đơn vãng lai (guest != null).
     */
    static final String[] PUBLIC_POST_ENDPOINTS = {
            "/user/signup",
            "/user/signup_guest",
            "/user/send_otp_mail",
            "/user/check_otp",
            "/api/v1/orders",
            "/api/v1/payments/vnpay",
            "/order/create_cod",
            "/api/payment/create"
    };

    private final CustomUserDetailService customUserDetailService;
    private final CustomJwtFilter customJwtFilter;
    private final ObjectMapper objectMapper;

    @Bean
    public AuthenticationManager authenticationManager(HttpSecurity httpSecurity) throws Exception {
        AuthenticationManagerBuilder builder = httpSecurity.getSharedObject(AuthenticationManagerBuilder.class);
        builder.userDetailsService(customUserDetailService).passwordEncoder(passwordEncoder());
        return builder.build();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_ENDPOINTS).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        // Chưa đăng nhập / token hết hạn -> 401 (FE chuyển sang trang đăng nhập)
                        .authenticationEntryPoint((req, res, e) -> writeError(res, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((req, res, e) -> writeError(res, ErrorCode.ACCESS_DENIED)));

        http.addFilterBefore(customJwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** static: tạo được trước class này, vì UserService (mà class này cần gián tiếp) cũng dùng nó. */
    @Bean
    public static PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private void writeError(HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.builder()
                .status(code.getHttpStatus().value())
                .message(code.getMessage())
                .build());
    }
}
