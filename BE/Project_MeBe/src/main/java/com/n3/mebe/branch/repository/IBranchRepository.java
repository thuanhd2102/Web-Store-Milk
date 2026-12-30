package com.n3.mebe.branch.repository;

import com.n3.mebe.branch.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IBranchRepository extends JpaRepository<Branch, Integer> {

    boolean existsByCode(String code);

    List<Branch> findAllByOrderByBranchIdAsc();
}
