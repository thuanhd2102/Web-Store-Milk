package com.n3.mebe.branch.repository;

import com.n3.mebe.branch.dto.StaffResponse;
import com.n3.mebe.branch.entity.StaffBranch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface IStaffBranchRepository extends JpaRepository<StaffBranch, StaffBranch.Key> {

    List<StaffBranch> findByIdBranchId(int branchId);

    @Query("SELECT s.id.branchId FROM StaffBranch s WHERE s.id.userId = :userId")
    Set<Integer> findBranchIdsOf(@Param("userId") int userId);

    @Query("SELECT s.id.branchId AS branchId, new com.n3.mebe.branch.dto.StaffResponse(u.userId, u.firstName, u.lastName, u.email) "
            + "AS staff FROM StaffBranch s JOIN User u ON u.userId = s.id.userId ORDER BY u.userId")
    List<Row> findAllStaff();

    /** Người có thể gán vào cửa hàng: tài khoản có vai trò nội bộ (không chỉ là khách hàng). */
    @Query("SELECT new com.n3.mebe.branch.dto.StaffResponse(u.userId, u.firstName, u.lastName, u.email) FROM User u "
            + "WHERE EXISTS (SELECT 1 FROM IamUserRole r WHERE r.id.userId = u.userId AND r.role.code NOT IN ('MEMBER', 'GUEST')) "
            + "ORDER BY u.userId")
    List<StaffResponse> findCandidates();

    interface Row {
        Integer getBranchId();

        StaffResponse getStaff();
    }
}
