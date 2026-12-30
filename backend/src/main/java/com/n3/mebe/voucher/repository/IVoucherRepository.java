package com.n3.mebe.voucher.repository;


import com.n3.mebe.voucher.entity.Voucher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IVoucherRepository extends JpaRepository<Voucher, Integer> {


    Voucher findByVoucherCode(String code);

    boolean existsByVoucherCode(String code);

    @Query("SELECT v FROM Voucher v WHERE LOWER(v.name) LIKE LOWER(CONCAT('%', :name, '%'))")
    List<Voucher> searchByName(@Param("name")String name);

    /** Dùng 1 lượt voucher, nguyên tử. Trả về 0 nếu đã hết lượt. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Voucher v SET v.quantity = v.quantity - 1 WHERE v.voucherId = :id AND v.quantity >= 1")
    int consumeOne(@Param("id") int voucherId);

}
