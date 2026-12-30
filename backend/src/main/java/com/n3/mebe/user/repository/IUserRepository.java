package com.n3.mebe.user.repository;

import com.n3.mebe.user.entity.UserRole;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.n3.mebe.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IUserRepository extends JpaRepository<User, Integer> {
    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByPhoneNumber(String phoneNumber);

    User findByEmail(String email);

    User findByUsername(String username);

    @Query("SELECT u FROM User u WHERE LOWER(u.firstName) LIKE LOWER(CONCAT('%', :name, '%'))" +
            " OR LOWER(u.lastName) LIKE LOWER(CONCAT('%', :name, '%'))")
    List<User> findByName(String name);

    /** @param q tìm trong họ, tên, email; rỗng = lấy hết. @param role null = mọi vai trò */
    @Query("SELECT u FROM User u WHERE (:role IS NULL OR u.role = :role)"
            + " AND (:q = '' OR LOWER(u.firstName) LIKE LOWER(CONCAT('%', :q, '%'))"
            + " OR LOWER(u.lastName) LIKE LOWER(CONCAT('%', :q, '%'))"
            + " OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%')))")
    Page<User> search(@Param("q") String q, @Param("role") UserRole role, Pageable pageable);



}
