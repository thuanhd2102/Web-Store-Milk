package com.n3.mebe.catalog.service;

import java.math.BigDecimal;
import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.catalog.dto.response.ProductResponse;
import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import org.springframework.data.repository.query.Param;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface IProductService {

    List<ProductResponse> getListProduct();

    Product getProductById(int id);

    /** Lấy nhiều sản phẩm theo id (1 câu SQL). Id không tồn tại thì không có trong kết quả. */
    List<Product> getProductsByIds(Collection<Integer> ids);

    /** Trừ kho nguyên tử cho cả đơn; thiếu hàng thì ném AppException(PRODUCT_QUANTITY_END). */
    void reserveStock(Map<Integer, Integer> quantityByProductId);

    /** Trả hàng về kho (huỷ đơn). */
    void releaseStock(int productId, int quantity);


    ProductResponse getProductByIdResponse(int id);

//    Product createProduct(ProductRequest productRequest);

    boolean createProduct(MultipartFile file, ProductRequest request);

    boolean updateProduct(int id,MultipartFile file, ProductRequest request);

    boolean setStatus(int prId, ProductStatus status);

    void deleteProduct(int id);

    void deleteProductReal(int id);

    List<ProductResponse> getProductResponseList(String cate);

    List<ProductResponse> getListProductByName(String name);

    List<ProductResponse> getListProductCreatedAtDesc();

    List<ProductResponse> getListProductCreatedAtAsc();

    List<ProductResponse> getListProductByPriceDesc();

    List<ProductResponse> getListProductByPriceAcs();

    List<ProductResponse> sortProductByPriceMinToMax(BigDecimal min, BigDecimal max);

    List<ProductResponse> sortProductByAToZ();

    List<ProductResponse> sortProductByZToA();

    List<ProductResponse> getProductBestSeller();
}
