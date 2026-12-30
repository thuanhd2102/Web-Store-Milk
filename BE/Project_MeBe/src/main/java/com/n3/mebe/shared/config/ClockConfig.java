package com.n3.mebe.shared.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Đồng hồ dùng chung, để test có thể cố định thời gian (vd. kiểm tra voucher hết hạn). */
@Configuration
public class ClockConfig {

    /** Cửa hàng ở Việt Nam: ngày hết hạn voucher, ngày in trong mail tính theo giờ này, dù server đặt ở đâu. */
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
