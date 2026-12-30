package com.n3.mebe.iam.listener;

import com.n3.mebe.iam.service.IamAuthorityService;
import com.n3.mebe.iam.service.UserRoleService;
import com.n3.mebe.user.event.UserAccessChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Nghe thay đổi từ module user. Chạy đồng bộ, trong cùng transaction với thay đổi (nếu có):
 * lỗi ở đây (vd. gỡ super admin cuối cùng) sẽ rollback cả thay đổi bên user.
 */
@Component
@RequiredArgsConstructor
public class UserAccessEventListener {

    private final UserRoleService userRoleService;
    private final IamAuthorityService authorityService;

    @EventListener
    public void on(UserAccessChangedEvent event) {
        switch (event.change()) {
            case CREATED -> userRoleService.assignDefaultIfMissing(event.userId(), event.legacyRole());
            case ROLE_CHANGED -> userRoleService.syncFromLegacy(event.userId(), event.legacyRole());
            case STATUS_CHANGED, DELETED -> {
                userRoleService.requireCanDisable(event.userId());
                authorityService.evictUser(event.userId());
            }
            case CREDENTIALS_CHANGED -> userRoleService.requireCanChangeCredentials(event.userId());
        }
    }
}
