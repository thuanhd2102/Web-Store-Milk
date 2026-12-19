package com.n3.mebe.iam.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.n3.mebe.iam.service.IamAuthorityService;
import com.n3.mebe.shared.security.ResolvedAccess;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.time.Duration;

/**
 * Cache quyền trên Redis, lưu dạng JSON (không dùng Java serialization: đổi class hay DevTools nạp lại class
 * vẫn đọc được, và xem được bằng redis-cli). TTL mặc định 10 phút; thay đổi phân quyền vẫn xoá cache ngay,
 * TTL chỉ là lưới an toàn.
 */
@Configuration
public class IamCacheConfig {

    @Bean
    public RedisCacheManagerBuilderCustomizer iamCacheCustomizer(@Value("${iam.cache.ttl:PT10M}") Duration ttl,
                                                                 ObjectMapper objectMapper) {
        var serializer = new Jackson2JsonRedisSerializer<>(objectMapper, ResolvedAccess.class);
        return builder -> builder.withCacheConfiguration(IamAuthorityService.CACHE,
                RedisCacheConfiguration.defaultCacheConfig()
                        .entryTtl(ttl)
                        .disableCachingNullValues()
                        .prefixCacheNameWith("mebe:")
                        .serializeValuesWith(SerializationPair.fromSerializer(serializer)));
    }
}
