package com.n3.mebe.shared.config;

import com.n3.mebe.shared.enums.LabeledEnum;
import com.n3.mebe.shared.web.RateLimitInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final RateLimitInterceptor rateLimitInterceptor;

    /** Chỉ có tác dụng với API gắn @RateLimit. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor);
    }

    /**
     * Cho phép @RequestParam / @PathVariable kiểu LabeledEnum nhận label,
     * vd. ?status=ban -> UserStatus.BANNED.
     */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverterFactory(new StringToLabeledEnumConverterFactory());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static class StringToLabeledEnumConverterFactory implements ConverterFactory<String, LabeledEnum> {
        @Override
        public <T extends LabeledEnum> Converter<String, T> getConverter(Class<T> targetType) {
            return source -> (T) LabeledEnum.fromLabel((Class) targetType, source);
        }
    }
}
