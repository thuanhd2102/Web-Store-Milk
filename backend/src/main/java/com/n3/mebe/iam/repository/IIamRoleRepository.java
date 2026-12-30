package com.n3.mebe.iam.repository;

import com.n3.mebe.iam.entity.IamRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IIamRoleRepository extends JpaRepository<IamRole, Integer> {

    Optional<IamRole> findByCode(String code);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = "permissions")
    List<IamRole> findAllByOrderByRoleIdAsc();

    @EntityGraph(attributePaths = "permissions")
    Optional<IamRole> findWithPermissionsByRoleId(Integer roleId);

    @EntityGraph(attributePaths = "permissions")
    List<IamRole> findAllWithPermissionsByRoleIdIn(Iterable<Integer> roleIds);
}
