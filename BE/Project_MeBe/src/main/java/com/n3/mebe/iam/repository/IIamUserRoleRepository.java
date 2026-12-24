package com.n3.mebe.iam.repository;

import com.n3.mebe.iam.entity.IamUserRole;
import com.n3.mebe.iam.entity.IamUserRoleId;
import com.n3.mebe.user.entity.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface IIamUserRoleRepository extends JpaRepository<IamUserRole, IamUserRoleId> {

    @Query("SELECT ur FROM IamUserRole ur JOIN FETCH ur.role WHERE ur.id.userId = :userId")
    List<IamUserRole> findByUserId(@Param("userId") int userId);

    @Query("SELECT ur FROM IamUserRole ur JOIN FETCH ur.role WHERE ur.id.userId IN :userIds")
    List<IamUserRole> findByUserIds(@Param("userIds") Collection<Integer> userIds);

    boolean existsByIdUserId(Integer userId);

    long countByIdRoleId(Integer roleId);

    /** Mã quyền (còn hiệu lực) của user qua tất cả role. */
    @Query("SELECT DISTINCT p.code FROM IamUserRole ur JOIN ur.role r JOIN r.permissions p "
            + "WHERE ur.id.userId = :userId AND p.active = true")
    List<String> findPermissionCodesByUserId(@Param("userId") int userId);

    /** Số user (khác excludedUserId) đang hoạt động và có role super admin. */
    @Query("SELECT COUNT(DISTINCT ur.id.userId) FROM IamUserRole ur, User u "
            + "WHERE u.userId = ur.id.userId AND ur.role.superAdmin = true "
            + "AND ur.id.userId <> :excludedUserId AND (u.status IS NULL OR u.status <> :banned)")
    long countActiveSuperAdminsExcept(@Param("excludedUserId") int excludedUserId,
                                      @Param("banned") UserStatus banned);
}
