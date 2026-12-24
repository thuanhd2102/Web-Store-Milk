package com.n3.mebe.shared.config;

import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Configuration;

/**
 * Bật Spring Cache (Redis nếu có, theo auto-config). Lỗi cache (Redis chết, dữ liệu cache cũ không
 * đọc được sau khi đổi class) chỉ ghi log và đọc thẳng DB, không làm hỏng request.
 */
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler(true);
    }
}
