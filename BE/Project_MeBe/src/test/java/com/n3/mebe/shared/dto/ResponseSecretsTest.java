package com.n3.mebe.shared.dto;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.core.type.filter.RegexPatternTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Không response nào được có trường mật khẩu, kể cả đã mã hoá (ModelMapper tự chép theo tên trường). */
class ResponseSecretsTest {

    @Test
    void noResponseDtoHasPasswordField() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile(".*\\.dto\\.(response\\..*|\\w*Response)")));
        var classes = scanner.findCandidateComponents("com.n3.mebe");
        assertThat(classes).hasSizeGreaterThan(10);

        List<String> leaks = new ArrayList<>();
        for (var bean : classes) {
            for (var field : Class.forName(bean.getBeanClassName()).getDeclaredFields()) {
                if (field.getName().toLowerCase().contains("password")) leaks.add(bean.getBeanClassName() + "." + field.getName());
            }
        }
        assertThat(leaks).isEmpty();
    }

    /** Trả thẳng entity là lộ cả những cột không định công khai (review từng lộ hash mật khẩu của User). */
    @Test
    void noControllerReturnsEntity() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<String> leaks = new ArrayList<>();
        for (var bean : scanner.findCandidateComponents("com.n3.mebe")) {
            for (var method : Class.forName(bean.getBeanClassName()).getDeclaredMethods()) {
                if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)
                        && method.getGenericReturnType().getTypeName().matches(".*\\.entity\\.(?!\\w*Status\\b).*")) {
                    leaks.add(bean.getBeanClassName() + "#" + method.getName());
                }
            }
        }
        assertThat(leaks).isEmpty();
    }
}
