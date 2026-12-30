package com.n3.mebe.order.service;

import com.n3.mebe.order.entity.OrderDetail;
import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Mẫu mail sai chỉ để lại một dòng log chứ không làm hỏng đơn, nên phải có test mới biết. */
class OrderMailTemplateTest {

    @Test
    void showsWhatWasBoughtAndThePricePaid() {
        String html = render(line("Sữa A", "100000", "80000"), line("Bỉm B", "50000", "0"));

        assertThat(html).contains("Sản phẩm: Sữa A", "a.png", "Sản phẩm: Bỉm B")
                .containsPattern("Giá: 80[.,]?000").containsPattern("Giá: 50[.,]?000")
                .doesNotContainPattern("Giá: 100[.,]?000");
    }

    private static OrderDetail line(String name, String price, String salePrice) {
        OrderDetail detail = new OrderDetail(); // không gắn product: mail chỉ dùng những gì đơn tự lưu
        detail.setProductName(name);
        detail.setProductImage("a.png");
        detail.setQuantity(1);
        detail.setPrice(new BigDecimal(price));
        detail.setSalePrice(new BigDecimal(salePrice));
        return detail;
    }

    private static String render(OrderDetail... lines) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine.process("orderVerify", new Context(Locale.forLanguageTag("vi"), Map.of("firstName", "A", "lastName", "B",
                "orderCode", "X", "shipAddress", "1 Lê Lợi", "orderDetails", List.of(lines),
                "totalAmount", new BigDecimal("130000"))));
    }
}
