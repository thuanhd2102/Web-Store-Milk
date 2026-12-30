package com.n3.mebe.catalog.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.EntityGraph;
import java.math.BigDecimal;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface IProductRepository extends JpaRepository<Product, Integer> {

    // ProductResponse cần subCategory + category -> load cùng lúc
    @Override
    @EntityGraph(attributePaths = {"subCategory", "subCategory.category"})
    List<Product> findAll();


    /** @param name rỗng = lấy hết */
    @EntityGraph(attributePaths = {"subCategory", "subCategory.category"})
    @Query("SELECT p FROM Product p WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%'))")
    Page<Product> search(@Param("name") String name, Pageable pageable);

    boolean existsByName(String name);

    Product findByName(String name);

    List<Product> findBySubCategorySlug(String slug);

    @Query("SELECT p FROM Product p WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%'))")
    List<Product> findProductByName(@Param("name") String name);


    @Query("SELECT p FROM Product p WHERE p.quantity != 0 ORDER BY p.createAt DESC")
    List<Product> findAllProductByCreatedAtDesc();

    @Query("SELECT p FROM Product p ORDER BY p.createAt ASC ")
    List<Product> findAllProductByCreatedAtAsc();

    @Query("SELECT p FROM Product p ORDER BY p.price ASC ")
    List<Product> findAllProductByPriceAsc();

    @Query("SELECT p FROM Product p ORDER BY p.price DESC ")
    List<Product> findAllProductByPriceDesc();

    @Query("SELECT p FROM Product p WHERE p.price > :min AND p.price < :max")
    List<Product> sortProductByPriceMinToMax(@Param("min") BigDecimal min, @Param("max") BigDecimal max);

    List<Product> findAllByOrderByNameAsc();

    List<Product> findAllByOrderByNameDesc();

    List<Product> findAllByOrderByTotalSoldDesc();

    /**
     * Trừ kho nguyên tử: chỉ trừ khi còn đủ hàng. Trả về số dòng bị ảnh hưởng (0 = không đủ hàng).
     * DB khoá dòng trong lúc UPDATE nên 2 request đồng thời không thể cùng bán quá tồn kho.
     * Tăng version để thao tác đang giữ bản Product cũ (vd. admin sửa sản phẩm) bị từ chối.
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Product p SET p.quantity = p.quantity - :qty, p.totalSold = p.totalSold + :qty, "
            + "p.version = p.version + 1 "
            + "WHERE p.productId = :id AND p.quantity >= :qty")
    int reserveStock(@Param("id") int productId, @Param("qty") int quantity);

    /** Trả hàng về kho (huỷ đơn). Trạng thái đổi bằng markStatusWhenRestocked, để sản phẩm ngừng bán không tự mở bán lại. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Product p SET p.quantity = p.quantity + :qty, p.totalSold = p.totalSold - :qty, "
            + "p.version = p.version + 1 "
            + "WHERE p.productId = :id")
    int releaseStock(@Param("id") int productId, @Param("qty") int quantity);

    /** Cộng/trừ số bán được trên web, không đụng số đã bán. Trả về 0 nếu không đủ hàng. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Product p SET p.quantity = p.quantity + :delta, p.version = p.version + 1 "
            + "WHERE p.productId = :id AND p.quantity + :delta >= 0")
    int changeQuantity(@Param("id") int productId, @Param("delta") int delta);

    /** Huỷ đơn mà hàng về kho khác kho online: chỉ giảm số đã bán. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Product p SET p.totalSold = p.totalSold - :qty, p.version = p.version + 1 WHERE p.productId = :id")
    int reduceTotalSold(@Param("id") int productId, @Param("qty") int quantity);

    long countByProductIdIn(Collection<Integer> productIds);

    /** Có hàng trở lại: "Hết hàng" thành "Còn hàng". Sản phẩm ngừng bán giữ nguyên. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Product p SET p.status = :inStock, p.version = p.version + 1 "
            + "WHERE p.productId IN :ids AND p.quantity > 0 AND p.status = :outOfStock")
    int markStatusWhenRestocked(@Param("ids") Collection<Integer> productIds,
                                @Param("outOfStock") ProductStatus outOfStock, @Param("inStock") ProductStatus inStock);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE Product p SET p.status = :outOfStock WHERE p.quantity <= 0 AND p.status = :inStock")
    int markAllEmpty(@Param("inStock") ProductStatus inStock, @Param("outOfStock") ProductStatus outOfStock);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE Product p SET p.status = :inStock WHERE p.quantity > 0 AND p.status = :outOfStock")
    int markAllRestocked(@Param("outOfStock") ProductStatus outOfStock, @Param("inStock") ProductStatus inStock);

    /** Đánh dấu "Hết hàng" cho các sản phẩm vừa bị trừ về 0. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Product p SET p.status = :status, p.version = p.version + 1 "
            + "WHERE p.productId IN :ids AND p.quantity <= 0")
    int markStatusWhenEmpty(@Param("ids") Collection<Integer> productIds,
                            @Param("status") ProductStatus outOfStock);
}
