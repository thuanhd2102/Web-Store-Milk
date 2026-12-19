package com.n3.mebe.auth.security;

import com.n3.mebe.shared.security.AuthenticatedUser;
import com.n3.mebe.shared.security.AuthorityResolver;
import com.n3.mebe.shared.security.ResolvedAccess;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Đọc Bearer token, tra quyền hiện tại của user qua {@link AuthorityResolver} rồi đặt vào SecurityContext.
 * Token sai/hết hạn, hoặc user bị khoá/xoá → không xác thực (endpoint cần đăng nhập sẽ trả 401).
 */
@Component
@RequiredArgsConstructor
public class CustomJwtFilter extends OncePerRequestFilter {

    private final JwtUtilHelper jwtUtilHelper;
    private final AuthorityResolver authorityResolver;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String token = getTokenFromHeader(request);
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            jwtUtilHelper.parse(token).ifPresent(claims -> {
                ResolvedAccess access = authorityResolver.resolve(claims.userId());
                if (!access.active()) {
                    return;
                }
                List<SimpleGrantedAuthority> authorities = access.authorities().stream()
                        .map(SimpleGrantedAuthority::new).toList();
                var authentication = new UsernamePasswordAuthenticationToken(
                        new AuthenticatedUser(claims.userId(), access.username()), null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            });
        }
        filterChain.doFilter(request, response);
    }

    private String getTokenFromHeader(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
