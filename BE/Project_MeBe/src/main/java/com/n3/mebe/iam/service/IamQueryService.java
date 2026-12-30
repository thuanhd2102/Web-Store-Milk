package com.n3.mebe.iam.service;

import com.n3.mebe.iam.dto.AuditResponse;
import com.n3.mebe.iam.dto.MyPermissionsResponse;
import com.n3.mebe.shared.dto.PageResponse;
import com.n3.mebe.iam.dto.PermissionGroupResponse;
import com.n3.mebe.iam.entity.IamAudit;
import com.n3.mebe.iam.entity.IamPermission;
import com.n3.mebe.iam.repository.IIamAuditRepository;
import com.n3.mebe.iam.repository.IIamPermissionRepository;
import com.n3.mebe.shared.security.AuthenticatedUser;
import com.n3.mebe.shared.security.ResolvedAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class IamQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final IIamPermissionRepository permissionRepository;
    private final IIamAuditRepository auditRepository;
    private final IamAuthorityService authorityService;

    /** Quyền còn hiệu lực, nhóm theo module, giữ thứ tự khai báo trong code. */
    @Transactional(readOnly = true)
    public List<PermissionGroupResponse> permissionGroups() {
        Map<String, List<PermissionGroupResponse.Item>> items = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        for (IamPermission p : permissionRepository.findAllByActiveTrueOrderByModuleAscSortOrderAsc()) {
            names.putIfAbsent(p.getModule(), p.getModuleName());
            items.computeIfAbsent(p.getModule(), k -> new ArrayList<>())
                    .add(new PermissionGroupResponse.Item(p.getCode(), p.getName(), p.getDescription(), p.getScope()));
        }
        return items.entrySet().stream()
                .map(e -> new PermissionGroupResponse(e.getKey(), names.get(e.getKey()), e.getValue()))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditResponse> audit(String targetType, String targetId, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<IamAudit> result = StringUtils.hasText(targetType) && StringUtils.hasText(targetId)
                ? auditRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDescAuditIdDesc(
                        targetType.toUpperCase(), targetId, pageable)
                : auditRepository.findAllByOrderByCreatedAtDescAuditIdDesc(pageable);
        return new PageResponse<>(result.map(a -> new AuditResponse(a.getAuditId(), a.getActorUserId(), a.getAction(),
                a.getTargetType(), a.getTargetId(), a.getDetail(), a.getCreatedAt())).getContent(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    public MyPermissionsResponse me(AuthenticatedUser user) {
        ResolvedAccess access = authorityService.resolve(user.userId());
        List<String> roles = new ArrayList<>();
        List<String> permissions = new ArrayList<>();
        for (String a : access.authorities()) {
            if (a.startsWith("ROLE_")) {
                roles.add(a.substring(5));
            } else {
                permissions.add(a);
            }
        }
        return new MyPermissionsResponse(user.userId(), user.username(),
                access.authorities().contains(IamAuthorityService.SUPER_ADMIN_AUTHORITY), roles, permissions);
    }
}
