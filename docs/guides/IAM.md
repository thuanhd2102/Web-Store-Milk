# Phân quyền (module `iam`)

Phân quyền động theo hướng low-code: admin tự tạo vai trò (role), tick chọn quyền, gán role cho người dùng trên trang quản trị. Thay đổi **có hiệu lực ngay ở request kế tiếp**, không cần sửa code, deploy lại hay bắt người dùng đăng nhập lại.

Thiết kế theo `docs/plans/BE_EXTENSIBILITY_PLAN.md` mục 4.

## 1. Ý tưởng chính

```
Code (cố định)                              Dữ liệu (admin sửa trên giao diện)
──────────────────────────────────          ─────────────────────────────────────
@PreAuthorize("hasAuthority(                Role "CSKH" = { order:read:all, user:read:all }
   'product:create')")                ◄──   gán cho user A, user B
*Permissions.java khai báo quyền            iam_role, iam_role_permission, iam_user_role
```

- **Code chỉ biết permission** (`product:create`), không bao giờ so tên role (`role == ADMIN`).
- **Role là dữ liệu.** 4 role hệ thống có sẵn: `SUPER_ADMIN` (tự có mọi quyền, kể cả quyền thêm sau này), `STAFF`, `MEMBER`, `GUEST`. Admin sửa được quyền của `STAFF`/`MEMBER`/`GUEST` và tạo thêm role tuỳ ý.
- **JWT chỉ chứa danh tính** (`sub` = username, `uid`, `exp`). Quyền được tra mỗi request theo `uid`, có cache Redis (`mebe:iam-access::{userId}`). Đổi role/quyền, khoá hay xoá tài khoản đều xoá cache ngay.

## 2. Mở rộng: mỗi việc chỉ thêm đúng một thứ

| Muốn | Làm gì | Không phải sửa |
|---|---|---|
| Thêm quyền cho module có sẵn | Thêm 1 hằng số + 1 dòng `PermissionDefinition.of(...)` trong `XxxPermissions` của module | Migration, security config, iam |
| Module mới có quyền riêng | Tạo 1 class `@Component` implement `PermissionProvider` (copy `voucher/VoucherPermissions.java`) | iam, security config |
| Bảo vệ endpoint mới | Gắn `@PreAuthorize("hasAuthority('report:view')")` lên method | Security config (trừ khi endpoint phải công khai) |
| Quyền "của mình / của mọi người" cho loại dữ liệu mới | Tạo 1 bean implement `OwnershipResolver` (copy `order/security/OrderOwnershipResolver.java`), khai báo `xxx:yyy:own` + `xxx:yyy:all`, rồi dùng `@PreAuthorize("@access.can('xxx:yyy', 'loai', #id)")` | AccessGuard, iam |
| Đổi role mặc định cho người mới đăng ký | Sửa `iam/service/DefaultRolePolicy.java` | Module user |
| Đổi cách tra quyền (Casbin, Keycloak, tách `iam` thành service riêng) | Viết bean khác implement `shared/security/AuthorityResolver` | Controller, `@PreAuthorize`, module khác |

Khi app khởi động, `PermissionSyncService` ghi mọi quyền trong code vào bảng `iam_permission`. Quyền mới tự hiện trên màn hình tick chọn; quyền bị xoá khỏi code thì chuyển `is_active = 0` (không xoá, để giữ lịch sử).

**Lưới an toàn:** `EndpointSecurityCoverageTest` sẽ báo đỏ nếu:
- `@PreAuthorize` dùng một quyền chưa khai báo (gõ sai tên quyền nghĩa là không ai gọi được endpoint), hoặc
- một endpoint POST/PUT/PATCH/DELETE không có `@PreAuthorize` mà cũng không nằm trong danh sách công khai.

## 3. Quy ước tên quyền

`module:hành-động[:phạm-vi]`, chữ thường, ví dụ `order:read:own`, `order:read:all`, `iam:user-role:assign`. App kiểm tra định dạng lúc khởi động; tên sai hoặc trùng thì app không chạy.

- `:own`: chỉ dữ liệu của chính mình. `:all`: dữ liệu của mọi người.
- `@access.can('order:read', 'order', #id)` cho qua khi user có `order:read:all`, hoặc có `order:read:own` và là chủ đơn.

## 4. Hai lớp kiểm tra

1. **URL** (`auth/security/CustomFilterSecurity`) chỉ quyết định có cần đăng nhập không. Công khai: `GET` catalog/voucher, đăng nhập, quên mật khẩu, đăng ký. Mọi request khác đều phải đăng nhập.
2. **Method** (`@PreAuthorize`) quyết định cần quyền gì.

Mã phản hồi:
- Chưa đăng nhập, token sai, hết hạn hoặc tài khoản bị khoá: **401**.
- Đã đăng nhập nhưng thiếu quyền: **403**.

## 5. Chống tự khoá và leo thang đặc quyền

- Chỉ cấp, gỡ hoặc sửa được những quyền mà **chính mình đang có**. Không tạo được role có quyền mình không có, không sửa được role mạnh hơn mình, không gán được role đó cho ai.
- Chỉ super admin mới gán hoặc sửa được role `SUPER_ADMIN`.
- Đổi email hoặc mật khẩu của người khác thì phải có mọi quyền của người đó (trừ khách hàng `MEMBER`), nếu không trả về 403. Lý do: có email hoặc mật khẩu là đăng nhập được thành họ.
- Luôn phải còn ít nhất 1 tài khoản super admin đang hoạt động (gỡ người cuối cùng trả về 409).
- Role hệ thống không xoá được và không đổi mã được. Role đang gán cho người dùng thì phải gỡ khỏi người dùng trước khi xoá.
- Mọi thay đổi đều ghi vào `iam_audit`: ai làm, làm gì, trước và sau.

## 6. API

| API | Quyền | Dùng cho |
|---|---|---|
| `GET /api/v1/iam/permissions` | `iam:role:read` | Màn hình tick chọn quyền (nhóm theo module, có tên hiển thị, mô tả, phạm vi) |
| `GET /api/v1/iam/roles`, `GET /roles/{id}` | `iam:role:read` | Danh sách role, số người đang dùng |
| `POST /api/v1/iam/roles` | `iam:role:manage` | Tạo role: `{"code","name","description","permissions":[...]}` |
| `PUT /api/v1/iam/roles/{id}` | `iam:role:manage` | Sửa role; gửi kèm `version` để chống ghi đè (lệch version trả 409) |
| `DELETE /api/v1/iam/roles/{id}` | `iam:role:manage` | Xoá role (không phải role hệ thống, không ai đang dùng) |
| `GET/PUT /api/v1/iam/users/{id}/roles` | `iam:role:read` / `iam:user-role:assign` | Xem / thay toàn bộ role của user: `{"roleIds":[...]}` |
| `GET /api/v1/iam/users/roles?ids=1,2,3` | `iam:role:read` | Role của nhiều user một lượt (cho trang danh sách) |
| `GET /api/v1/iam/audit?targetType=USER&targetId=2&page=0&size=20` | `iam:audit:read` | Nhật ký phân quyền |
| `GET /api/v1/me/permissions` | Đã đăng nhập | FE ẩn/hiện menu và nút theo quyền. FE chỉ ẩn cho dễ dùng, BE vẫn luôn kiểm tra |

### Trên FE

- Trang `/admin/role` (tab Vai trò, Nhật ký) và nút gán vai trò ở `/admin/user`. Danh sách quyền lấy từ API nên thêm quyền ở BE là tự hiện.
- `service/access.js`: `useAccess().can("order:update")` để ẩn/hiện nút trong trang admin.
- `components/navbarAdmin/adminMenu.js`: thêm mục menu = thêm một dòng. Route admin khai báo quyền bằng `anyOf` trong `App.js`.
- FE chỉ ẩn cho dễ dùng, BE vẫn luôn kiểm tra.

## 7. Dữ liệu (migration `V4__iam.sql`)

| Bảng | Ghi chú |
|---|---|
| `iam_permission` | Đồng bộ từ code; có `module_name`, `name`, `description`, `scope`, `sort_order`, `is_active` |
| `iam_role` | `is_system`, `is_super_admin`, `[version]` (optimistic lock) |
| `iam_role_permission` | FK cascade về role và permission |
| `iam_user_role` | Thay cho cột `[user].[role]`; FK về `[user]` (xoá user thì xoá theo) |
| `iam_audit` | Có index theo thời gian và theo đối tượng |

Cột `[user].[role]` cũ vẫn giữ để FE hiển thị. API cũ `/user/update_role` và `/user/update_admin` vẫn chạy: đổi cột cũ thì `iam` tự thay role tương ứng (qua `UserAccessChangedEvent`), cùng một transaction.

## 8. Lưu ý vận hành

- Token cũ (trước khi có module này) không có `exp`/`uid` nên bị từ chối: mọi người phải **đăng nhập lại một lần**.
- Hạn token: `jwt.expiration-minutes` (mặc định 1440). TTL cache quyền: `iam.cache.ttl` (mặc định `PT10M`, chỉ là lưới an toàn).
- Redis chết thì cache tự bỏ qua và đọc thẳng DB, request không lỗi.
