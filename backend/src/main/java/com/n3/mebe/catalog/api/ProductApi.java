package com.n3.mebe.catalog.api;

import java.util.Collection;
import java.util.List;

/** Cửa vào module catalog cho các module khác. */
public interface ProductApi {

    /** Lấy nhiều sản phẩm theo id (1 câu SQL). Id không tồn tại thì không có trong kết quả. */
    List<ProductInfo> findProducts(Collection<Integer> ids);
}
