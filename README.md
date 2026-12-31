# Web-Store-Milk (Me&Be)

Web bán sữa và đồ mẹ & bé: cửa hàng cho khách, trang quản trị, nhiều kho và cửa hàng, phân quyền động.

**Công nghệ:** Java 17, Spring Boot 4, SQL Server, Redis, Flyway · React 18, Ant Design

## Tìm ở đâu

```
├─ backend/     Spring Boot, chia theo nghiệp vụ
├─ frontend/    React, chia theo nghiệp vụ
├─ deploy/      Docker cho máy dev và cho server
└─ docs/
   ├─ guides/   hướng dẫn: học Spring theo code, phân quyền, nhật ký refactor
   ├─ plans/    kế hoạch, checklist
   └─ school/   tài liệu đồ án: SRS, use case, Jira
```

| Muốn sửa | Backend `backend/src/main/java/com/n3/mebe/` | Frontend `frontend/src/features/` |
|---|---|---|
| Đơn hàng | `order` | `order`, `admin/order` |
| Giỏ hàng | (chưa có, giỏ lưu trên trình duyệt) | `cart` |
| Thanh toán VNPay | `payment`, `order` | `order/checkout` |
| Sản phẩm, danh mục, đánh giá | `catalog` | `product`, `admin/product`, `admin/category` |
| Kho, chuyển kho | `inventory` | `admin/inventory` |
| Cửa hàng | `branch` | `admin/branch` |
| Voucher | `voucher` | (chưa có) |
| Đăng nhập, đăng ký, mật khẩu | `auth` | `account` |
| Tài khoản, địa chỉ | `user` | `account`, `admin/user` |
| Vai trò, quyền | `iam` | `admin/role` |
| Danh sách chờ hàng | `wishlist` | `wishlist`, `admin/wishlist` |
| Mail | `notification` | — |

- **Trong mỗi module backend:** `controller` nhận request → `service` xử lý → `repository` đọc ghi DB. `entity` là bảng, `dto` là dữ liệu vào ra. `api` là cửa chính: module khác chỉ được gọi vào đây, sai là `ArchitectureTest` đỏ.
- **Frontend có 3 tầng:** `app` (đường dẫn, layout) → `features` (nghiệp vụ) → `shared` (gọi API, component dùng chung). Tầng sau không được import tầng trước, ESLint sẽ cảnh báo.
- **Đổi database:** thêm file mới vào `backend/src/main/resources/db/migration/`, không sửa file cũ.

## Chạy trên máy

Lần đầu: chép `backend/.env.example` thành `backend/.env` rồi điền giá trị.

**1. Database và Redis** (nhóm `me-be` trong Docker Desktop):

```
docker compose -f deploy/docker-compose.dev.yml --env-file backend/.env up -d --wait
```

**2. Backend** (chạy trong `backend/`):

```
./mvnw spring-boot:run
```

**3. Frontend** (chạy trong `frontend/`):

```
npm ci
npm start
```

Tắt database: thay `up -d --wait` bằng `stop` trong lệnh ở bước 1.

## Test

```
cd backend
./mvnw test                                  # unit test
./mvnw test "-DexcludedTestGroups=none"      # thêm test với SQL Server thật, cần Docker

cd frontend
npm run lint
npm test -- --watchAll=false
```

GitHub chạy lại các bước này khi push: `.github/workflows/`.

## Đọc tiếp

- [Học Spring bằng dự án này](docs/guides/LEARN_SPRING.md)
- [Database: sơ đồ và quy tắc](docs/guides/DATABASE.md)
- [Phân quyền](docs/guides/IAM.md)
- [Kế hoạch e-commerce](docs/plans/ECOMMERCE_PLAN.md)
