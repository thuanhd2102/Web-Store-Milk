package com.n3.mebe.iam.service;

import com.n3.mebe.iam.entity.IamPermission;
import com.n3.mebe.iam.repository.IIamPermissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lúc khởi động: ghi mọi quyền trong code vào bảng iam_permission (thêm mới, cập nhật tên/mô tả),
 * quyền không còn trong code thì chuyển is_active = 0. Nhờ vậy thêm quyền chỉ cần sửa code,
 * không phải viết migration; giao diện quản trị tự thấy quyền mới.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PermissionSyncService implements ApplicationRunner {

    private final PermissionCatalog catalog;
    private final IIamPermissionRepository permissionRepository;
    private final IamAuthorityService authorityService;
    private final Clock clock;

    @Override
    @Transactional // gọi sync() bên dưới không đi qua proxy, nên transaction phải mở từ đây
    public void run(ApplicationArguments args) {
        sync();
    }

    @Transactional
    public SyncResult sync() {
        LocalDateTime now = LocalDateTime.now(clock);
        Map<String, IamPermission> existing = permissionRepository.findAll().stream()
                .collect(Collectors.toMap(IamPermission::getCode, Function.identity()));
        int added = 0, updated = 0, deactivated = 0;

        for (PermissionCatalog.Entry entry : catalog.entries()) {
            var def = entry.definition();
            IamPermission p = existing.remove(def.code());
            boolean isNew = p == null;
            if (isNew) {
                p = new IamPermission();
                p.setCode(def.code());
            }
            boolean changed = isNew
                    || !p.isActive()
                    || !Objects.equals(p.getModule(), entry.provider().module())
                    || !Objects.equals(p.getModuleName(), entry.provider().moduleName())
                    || !Objects.equals(p.getName(), def.name())
                    || !Objects.equals(p.getDescription(), def.description())
                    || !Objects.equals(p.getScope(), def.scope())
                    || p.getSortOrder() != entry.sortOrder();
            if (!changed) continue;

            p.setModule(entry.provider().module());
            p.setModuleName(entry.provider().moduleName());
            p.setName(def.name());
            p.setDescription(def.description());
            p.setScope(def.scope());
            p.setSortOrder(entry.sortOrder());
            p.setActive(true);
            p.setSyncedAt(now);
            permissionRepository.save(p);
            if (isNew) added++; else updated++;
        }

        // Còn lại trong map = quyền đã bị xoá khỏi code.
        for (IamPermission stale : existing.values()) {
            if (stale.isActive()) {
                stale.setActive(false);
                stale.setSyncedAt(now);
                permissionRepository.save(stale);
                deactivated++;
                log.warn("Quyền '{}' không còn trong code, đã chuyển sang ngừng sử dụng", stale.getCode());
            }
        }

        if (added + updated + deactivated > 0) {
            authorityService.evictAll();
        }
        log.info("Đồng bộ quyền: {} quyền trong code, thêm {}, cập nhật {}, ngừng {}",
                catalog.codes().size(), added, updated, deactivated);
        return new SyncResult(added, updated, deactivated);
    }

    public record SyncResult(int added, int updated, int deactivated) {
    }
}
