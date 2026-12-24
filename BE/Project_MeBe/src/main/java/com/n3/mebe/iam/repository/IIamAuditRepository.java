package com.n3.mebe.iam.repository;

import com.n3.mebe.iam.entity.IamAudit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IIamAuditRepository extends JpaRepository<IamAudit, Long> {

    Page<IamAudit> findAllByOrderByCreatedAtDescAuditIdDesc(Pageable pageable);

    Page<IamAudit> findByTargetTypeAndTargetIdOrderByCreatedAtDescAuditIdDesc(String targetType, String targetId,
                                                                             Pageable pageable);
}
