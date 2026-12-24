package com.n3.mebe.shared.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Mỗi IP chỉ được gọi API này {@code max} lần trong {@code windowSeconds} giây, quá thì nhận 429. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /** Tên nhóm đếm: các API cùng tên dùng chung một hạn mức. */
    String name();

    int max();

    int windowSeconds() default 60;
}
