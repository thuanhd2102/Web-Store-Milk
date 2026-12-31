package com.n3.mebe.order.repository;

import java.util.Optional;
import com.n3.mebe.order.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IOrderRepository extends JpaRepository<Order, Integer> {

    // Trang theo dõi đơn: lấy đơn và các dòng hàng trong một câu
    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.orderDetails WHERE o.userId = :userId")
    List<Order> findWithDetailsByUserId(@Param("userId") int userId);

    List<Order> findByUserId(int userId);

    List<Order> findByEmail(String email);


    Order findFirstByEmailOrderByCreatedAtAsc(String email);

    List<Order> findByPhoneNumber(String phoneNumber);

    boolean existsByVoucherIdAndUserId(int voucherId, int userId);

    boolean existsByOrderCode(String code);

    Order findByOrderCode(String code);

    Optional<Order> findByIdempotencyKey(String idempotencyKey);

    /** userId của chủ đơn (dùng cho kiểm tra quyền :own). Đơn của khách vãng lai không có user → empty. */
    @Query("SELECT o.userId FROM Order o WHERE o.orderId = :id")
    Optional<Integer> findOwnerIdById(@Param("id") int id);

    @Query("SELECT o.userId FROM Order o WHERE o.orderCode = :code")
    Optional<Integer> findOwnerIdByOrderCode(@Param("code") String code);
}
