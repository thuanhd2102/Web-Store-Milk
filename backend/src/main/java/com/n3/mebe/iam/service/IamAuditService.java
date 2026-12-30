package com.n3.mebe.iam.service;

import com.n3.mebe.iam.entity.IamAudit;
import com.n3.mebe.iam.repository.IIamAuditRepository;
import com.n3.mebe.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/** Ghi nhật ký phân quyền, chung transaction với thay đổi (thay đổi rollback thì nhật ký cũng rollback). */
@Service
@RequiredArgsConstructor
public class IamAuditService {

    public static final String TARGET_ROLE = "ROLE";
    public static final String TARGET_USER = "USER";

    private final IIamAuditRepository auditRepository;
    private final Clock clock;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String targetType, Object targetId, String detail) {
        IamAudit audit = new IamAudit();
        audit.setActorUserId(CurrentUser.id().orElse(null));
        audit.setAction(action);
        audit.setTargetType(targetType);
        audit.setTargetId(String.valueOf(targetId));
        audit.setDetail(detail != null && detail.length() > IamAudit.MAX_DETAIL
                ? detail.substring(0, IamAudit.MAX_DETAIL - 3) + "..." : detail);
        audit.setCreatedAt(LocalDateTime.now(clock));
        auditRepository.save(audit);
    }
}
