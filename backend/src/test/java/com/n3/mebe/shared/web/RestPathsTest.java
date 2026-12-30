package com.n3.mebe.shared.web;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Mọi API nằm dưới /api/v1, tên tài nguyên viết thường, nối bằng gạch ngang. Đường dẫn cũ chỉ là tên gọi thêm. */
class RestPathsTest {

    private static final String REST = "/api/v1(/([a-z]+(-[a-z]+)*|\\{[A-Za-z_]+}))+";

    /** VNPay gọi theo địa chỉ đã đăng ký, hoặc API cũ đã có cách gọi khác và FE không còn dùng. Đừng thêm vào đây. */
    private static final Set<String> LEGACY_ONLY = Set.of(
            "OrderController#createOrderByVNPay", "VnpayController#transaction", "VnpayController#ipn",
            "ProductController#deleteProduct", "ProductController#sortCreatAtAsc", "ProductController#sortProductByPriceDesc",
            "ProductController#sortProductByPriceAsc", "ProductController#sortProductAToZ", "ProductController#sortProductZToA");

    @Test
    void everyEndpoint_hasRestPath() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));
        List<String> problems = new ArrayList<>();
        int checked = 0;
        for (var bean : scanner.findCandidateComponents("com.n3.mebe")) {
            Class<?> controller = Class.forName(bean.getBeanClassName());
            if (controller.isMemberClass()) continue; // controller giả trong test khác
            RequestMapping onClass = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
            String base = onClass == null || onClass.path().length == 0 ? "" : onClass.path()[0];
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                String name = controller.getSimpleName() + "#" + method.getName();
                if (mapping == null || LEGACY_ONLY.contains(name)) continue;
                checked++;
                String[] paths = mapping.path().length == 0 ? new String[]{""} : mapping.path();
                if (Arrays.stream(paths).noneMatch(p -> (base + p).matches(REST))) {
                    problems.add(name + " " + base + Arrays.toString(paths));
                }
            }
        }
        assertThat(checked).isGreaterThan(80);
        assertThat(problems).isEmpty();
    }
}
