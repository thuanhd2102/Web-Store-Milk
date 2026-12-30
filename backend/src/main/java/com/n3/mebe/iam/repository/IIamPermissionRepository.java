package com.n3.mebe.iam.repository;

import com.n3.mebe.iam.entity.IamPermission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IIamPermissionRepository extends JpaRepository<IamPermission, String> {

    List<IamPermission> findAllByActiveTrueOrderByModuleAscSortOrderAsc();
}
