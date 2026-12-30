package com.n3.mebe.shared.dto;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Tạo PageRequest từ tham số client gửi: số trang âm thành 0, mỗi trang 1-100 dòng. */
public final class Paging {

    private static final int MAX_SIZE = 100;

    private Paging() {
    }

    public static PageRequest of(int page, int size) {
        return of(page, size, Sort.unsorted());
    }

    public static PageRequest of(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_SIZE), sort);
    }
}
