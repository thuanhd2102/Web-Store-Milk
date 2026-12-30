package com.n3.mebe.iam.service;

import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Gom quyền từ mọi bean {@link PermissionProvider}. Kiểm tra lúc khởi động: mã quyền đúng định dạng
 * và không trùng giữa các module (lỗi thì app không lên, phát hiện ngay khi dev).
 */
@Component
public class PermissionCatalog {

    /** module:hành-động[:phạm-vi], chữ thường, vd {@code order:read:own}, {@code iam:user-role:assign}. */
    static final Pattern CODE_PATTERN = Pattern.compile("^[a-z][a-z0-9-]*(:[a-z][a-z0-9-]*){1,3}$");

    public record Entry(PermissionProvider provider, PermissionDefinition definition, int sortOrder) {
    }

    private final Map<String, Entry> entries;

    public PermissionCatalog(List<PermissionProvider> providers) {
        Map<String, Entry> map = new LinkedHashMap<>();
        for (PermissionProvider provider : providers) {
            int order = 0;
            for (PermissionDefinition def : provider.permissions()) {
                if (!CODE_PATTERN.matcher(def.code()).matches()) {
                    throw new IllegalStateException("Mã quyền sai định dạng: '" + def.code() + "' ("
                            + provider.getClass().getSimpleName() + ")");
                }
                Entry previous = map.put(def.code(), new Entry(provider, def, order++));
                if (previous != null) {
                    throw new IllegalStateException("Mã quyền bị khai báo 2 lần: '" + def.code() + "' ("
                            + previous.provider().getClass().getSimpleName() + ", "
                            + provider.getClass().getSimpleName() + ")");
                }
            }
        }
        this.entries = Collections.unmodifiableMap(map);
    }

    public Set<String> codes() {
        return entries.keySet();
    }

    public boolean contains(String code) {
        return entries.containsKey(code);
    }

    public List<Entry> entries() {
        return List.copyOf(entries.values());
    }
}
