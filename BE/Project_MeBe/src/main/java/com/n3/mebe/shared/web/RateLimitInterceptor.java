package com.n3.mebe.shared.web;

import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;

/**
 * Giới hạn số lần gọi theo IP cho các API có {@link RateLimit}, đếm bằng Redis theo cửa sổ cố định.
 * Chạy sau reverse proxy thì phải đặt FORWARD_HEADERS_STRATEGY=native, nếu không mọi khách bị tính chung IP của proxy.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final StringRedisTemplate redis;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RateLimit limit = method.getMethodAnnotation(RateLimit.class);
        if (limit == null) {
            return true;
        }
        long now = System.currentTimeMillis() / 1000;
        long window = now / limit.windowSeconds();
        if (count(limit, request.getRemoteAddr(), window) > limit.max()) {
            response.setHeader("Retry-After", String.valueOf((window + 1) * limit.windowSeconds() - now));
            throw new AppException(ErrorCode.TOO_MANY_REQUESTS);
        }
        return true;
    }

    private long count(RateLimit limit, String ip, long window) {
        // Số thứ tự cửa sổ nằm trong key: dù lệnh expire bị lỡ thì IP cũng không bị chặn mãi
        String key = "rate_limit:" + limit.name() + ":" + ip + ":" + window;
        try {
            Long count = redis.opsForValue().increment(key);
            redis.expire(key, Duration.ofSeconds(limit.windowSeconds()));
            return count == null ? 0 : count;
        } catch (DataAccessException e) {
            // Redis chết thì cho qua: thà mất giới hạn còn hơn không ai đặt hàng được
            log.warn("Không đếm được rate limit {}: {}", limit.name(), e.getMessage());
            return 0;
        }
    }
}
