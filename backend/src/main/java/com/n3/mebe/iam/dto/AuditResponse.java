package com.n3.mebe.iam.dto;

import java.time.LocalDateTime;

public record AuditResponse(Long auditId, Integer actorUserId, String action, String targetType, String targetId,
                            String detail, LocalDateTime createdAt) {
}
