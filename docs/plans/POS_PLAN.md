# Plan: Quản lý cửa hàng và bán hàng tại quầy (POS)

> Mục tiêu: nhân viên bán sữa và đồ mẹ & bé ngay tại cửa hàng, dùng chung sản phẩm, kho, khách hàng, voucher và phân quyền với website. Một hệ thống, hai kênh bán: **WEB** và **POS**.
>
> Đọc cùng: `docs/plans/BE_EXTENSIBILITY_PLAN.md` (kiến trúc chung), `docs/guides/IAM.md` (phân quyền).
>
> **Nền tảng đa ngành:** `docs/plans/PLATFORM_PLAN.md` bổ sung biến thể (L1), tuỳ chọn/topping (L2), công thức (L3), quy trình đơn cấu hình được (L4), khu vực chế biến (L5), kênh/bảng giá (L6), thanh toán mở rộng (L7). Nơi nào plan này ghi "sản phẩm" trong kho, giá, mã vạch, dòng đơn thì hiểu là **biến thể (`variant_id`)**.

## 0. Đã làm (2026-12-30)

- **Nhiều cửa hàng, nhân viên theo cửa hàng, nhiều kho** (F1, K1): module `branch`, `inventory`, migration V7, trang admin **Cửa hàng** và **Kho hàng**.
- **Tồn theo kho và sổ kho** (K3): nhập, xuất huỷ, kiểm kê, chuyển kho (nháp → xuất → nhận/huỷ), mức tồn tối thiểu, lịch sử nhập xuất.
- **`product.quantity` = tồn của kho bán online.** Chỉ `StockLedger`/`StockService` được đổi, luôn cùng lúc với `stock_level`. Form sản phẩm không sửa được số lượng nữa.
- **Quyền:** `branch:manage`, `inventory:read`, `inventory:adjust`, `inventory:transfer`, `inventory:warehouse:manage`; `inventory:scope:all` là thấy mọi kho, không có thì chỉ thấy kho của cửa hàng được gán.
- **Khác với đặc tả bên dưới:** hàng đang chuyển nằm ở phiếu (`SHIPPED`), không có kho `TRANSIT`/`DAMAGED`; nhận thiếu thì ghi lý do. Chưa có `reserved`: đơn web trừ kho ngay lúc đặt.
- **Chưa làm:** quầy, ca và két, màn hình bán, mã vạch và đơn vị tính, lô và hạn sử dụng, nhà cung cấp và giá vốn, khuyến mãi.
- Đã xem module kho của `commerce-platform` (Java): cùng nguyên tắc, nhưng dùng biến thể và id UUID nên không gắn thẳng vào được.

---

## 1. Hiện trạng: những gì có thể dùng lại, những gì còn thiếu

| Đã có (dùng lại được) | Còn thiếu cho bán tại quầy |
|---|---|
| Đặt hàng trong 1 transaction, trừ kho nguyên tử, server tự tính tiền (Sprint 1) | **Mã vạch / SKU** cho sản phẩm (để quét) |
| Voucher có kiểm tra hạn, lượt dùng, mức tối thiểu | **Chi nhánh** và **tồn kho theo chi nhánh** (hiện chỉ có 1 con số `product.quantity`) |
| Phân quyền động `iam` (thêm quyền `pos:*` chỉ cần 1 file) | **Lô hàng và hạn sử dụng** (rất quan trọng với sữa) |
| `user.point` (điểm thành viên, chưa dùng) | **Đơn vị tính**: lon, lốc, thùng và quy đổi giữa chúng |
| Bảng `payment` | **Nhiều dòng thanh toán / 1 đơn** (khách trả một phần tiền mặt, một phần chuyển khoản) |
| Event sau commit (`OrderPlacedEvent`) | **Ca làm việc, két tiền**, đối soát cuối ca |
| | Trạng thái đơn cho bán tại quầy (hiện chỉ có các trạng thái giao hàng online) |
| | In hoá đơn, đổi/trả tại quầy, báo cáo theo ca/nhân viên |

---

## 2. Vai trò và quyền (dùng module `iam` có sẵn)

Thêm `pos/PosPermissions.java`, `inventory/InventoryPermissions.java`, `purchasing/PurchasingPermissions.java`, `promotion/PromotionPermissions.java`. Admin tự gán quyền cho role trên giao diện.

| Role gợi ý (dữ liệu, admin sửa được) | Quyền chính |
|---|---|
| **Thu ngân** (`CASHIER`) | `pos:shift:open`, `pos:sale:create`, `pos:sale:read:own`, `pos:sale:discount:small`, `pos:return:create`, `pos:customer:create` |
| **Quản lý cửa hàng** (`STORE_MANAGER`) | Mọi quyền của thu ngân, `pos:sale:read:branch`, `pos:sale:void`, `pos:sale:discount:large`, `pos:shift:close:any`, `pos:report:branch`, `inventory:receive`, `inventory:adjust`, `inventory:count` |
| **Nhân viên kho** (`WAREHOUSE`) | `inventory:read:branch`, `inventory:receipt:create`, `inventory:transfer:*`, `inventory:count:create`, `inventory:adjust` (chi tiết ở K1–K3) |
| **Thu mua** (`PURCHASING`) | `inventory:supplier:manage`, `inventory:po:*`, `inventory:receipt:confirm`, `inventory:cost:read` |
| **Marketing** (`MARKETING`) | `promotion:read`, `promotion:manage`, `promotion:report` (bật chương trình `promotion:activate` có thể để quản lý duyệt) |
| **Chủ / Admin** (`SUPER_ADMIN`) | Mọi quyền, mọi chi nhánh |

**Phạm vi theo chi nhánh:** thêm bảng `staff_branch (user_id, branch_id)`. Hai mức phạm vi:
- `...:branch`: chỉ xem/làm ở chi nhánh được gán.
- `...:all`: mọi chi nhánh.

Kiểm tra qua `OwnershipResolver`/`AccessGuard` giống cách đang làm với `:own`.

**Duyệt bởi quản lý (manager override):** thao tác nhạy cảm như huỷ đơn đã thanh toán, giảm giá vượt ngưỡng, mở két không bán thì quản lý nhập PIN ngay tại quầy. Server cấp một "phiếu duyệt" dùng 1 lần, hết hạn sau 60 giây, và ghi audit.

---

## 3. Tính năng cơ bản (MVP) và đặc tả

Mỗi tính năng gồm: mô tả, quy tắc nghiệp vụ, dữ liệu, API, tiêu chí nghiệm thu (AC).

### F1. Chi nhánh và quầy

- **Mô tả:** quản lý danh sách cửa hàng (tên, địa chỉ, SĐT, mã số thuế nếu có) và các quầy thu ngân trong từng cửa hàng.
- **Quy tắc:**
  - Mỗi chi nhánh có 1 kho riêng.
  - Website bán từ 1 kho được chỉ định (mặc định: kho tổng hoặc chi nhánh chính).
  - Mỗi quầy có mã riêng (`Q1-01`), dùng cho ca làm việc và in hoá đơn.
- **Dữ liệu:** `branch`, `register` (quầy), `staff_branch`.
- **API:** `GET/POST/PUT /api/v1/branches`, `/api/v1/branches/{id}/registers`.
- **AC:** tạo được chi nhánh và quầy; nhân viên chỉ thấy chi nhánh mình được gán.

### F2. Ca làm việc và két tiền

- **Mô tả:** thu ngân mở ca trước khi bán và đóng ca khi giao ca hoặc hết ngày.
- **Luồng:**
  1. **Mở ca:** chọn quầy, nhập tiền đầu ca (tiền lẻ để thối).
  2. **Trong ca:**
     - Mọi giao dịch gắn với ca.
     - Có thể ghi **thu/chi ngoài bán hàng** (ví dụ chi tiền mua nước, rút tiền nộp về), kèm lý do.
  3. **Đóng ca:**
     - Nhập tiền mặt đếm thực tế, theo từng mệnh giá (tuỳ chọn).
     - Hệ thống tính tiền mặt dự kiến = tiền đầu ca + thu tiền mặt − tiền mặt hoàn trả + thu khác − chi khác.
     - Hiện **chênh lệch**.
     - In biên bản đóng ca.
- **Quy tắc:**
  - Mỗi quầy chỉ có 1 ca đang mở, và mỗi thu ngân cũng chỉ có 1 ca đang mở.
  - Không bán được khi chưa mở ca.
  - Chênh lệch vượt ngưỡng (cấu hình, ví dụ 50.000đ) bắt buộc ghi lý do và cần quản lý xác nhận.
  - Ca đã đóng không sửa được; sai thì tạo phiếu điều chỉnh.
- **Dữ liệu:** `pos_shift` (register_id, cashier_id, opened_at, opening_cash, closed_at, counted_cash, expected_cash, difference, note, status), `pos_cash_movement` (shift_id, type IN/OUT, amount, reason, created_by).
- **API:** `POST /api/v1/pos/shifts/open`, `GET /api/v1/pos/shifts/current`, `POST /api/v1/pos/shifts/{id}/cash-movements`, `POST /api/v1/pos/shifts/{id}/close`, `GET /api/v1/pos/shifts/{id}/report`.
- **AC:**
  - Mở ca 500.000đ, bán tiền mặt 1.200.000đ, hoàn trả 100.000đ, chi 50.000đ thì tiền dự kiến là 1.550.000đ.
  - Thu ngân thứ hai không mở được ca trên quầy đang có ca mở.

### F3. Màn hình bán hàng

- **Mô tả:** màn hình tối ưu cho bàn phím và máy quét, thao tác nhanh.
- **Chức năng:**
  - **Thêm hàng:**
    - **Quét mã vạch**: máy quét hoạt động như bàn phím, gõ mã rồi Enter.
    - Gõ tìm theo tên/SKU (gợi ý ngay khi gõ).
    - Chọn nhanh từ danh mục yêu thích.
  - **Giỏ hàng:**
    - Sửa số lượng; chọn đơn vị (lon, lốc, thùng) và tự quy đổi giá.
    - Xoá dòng; ghi chú dòng.
  - **Giảm giá:**
    - Theo dòng hoặc theo đơn, tính theo % hoặc số tiền.
    - Hạn mức theo quyền: `discount:small` ≤ 5% hoặc ≤ 20.000đ; lớn hơn cần quản lý duyệt.
  - **Giữ đơn (park):** khách quên ví thì cất đơn lại, bán cho khách sau, rồi mở lại. Mở song song nhiều tab đơn.
  - **Hiển thị rõ:** tạm tính, giảm giá, voucher, điểm dùng, **tổng phải trả**, tồn kho tại chi nhánh.
- **Quy tắc:**
  - **Giá luôn do server tính** (dùng lại `OrderPricingService`); client chỉ hiển thị.
  - Cảnh báo khi bán quá tồn. Mặc định **chặn**; cho phép bán âm kho là một cấu hình riêng của chi nhánh.
  - Sản phẩm sắp hết hạn: hiện cảnh báo; nếu đã cấu hình bán giảm giá cận date thì tự áp giá.
  - Quét cùng một mã nhiều lần thì cộng số lượng, không tạo dòng mới.
- **API:**
  - `GET /api/v1/pos/products/lookup?barcode=...`: trả về sản phẩm, đơn vị, giá, tồn tại chi nhánh. Mục tiêu dưới 200ms.
  - `GET /api/v1/pos/products/search?q=`
  - `POST /api/v1/pos/carts/quote`: báo giá, không trừ kho.
  - `POST/GET/DELETE /api/v1/pos/parked-sales`
- **AC:**
  - Quét 1 mã vạch thì dòng hàng hiện ngay, đúng giá và tồn của chi nhánh.
  - Thu ngân giảm 10% thì bị yêu cầu PIN quản lý.

### F4. Khách hàng tại quầy, điểm thành viên

- **Mô tả:** tra khách theo SĐT; khách mới thì tạo nhanh (chỉ cần SĐT và tên); không bắt buộc có khách (khách lẻ).
- **Tích điểm:**
  - Ví dụ 10.000đ = 1 điểm, tính trên số tiền thực trả sau giảm giá, không tính phần trả bằng điểm.
  - Cộng điểm khi đơn **hoàn tất**; trừ lại khi trả hàng.
- **Dùng điểm:**
  - Ví dụ 1 điểm = 1.000đ, tối đa 50% giá trị đơn.
  - Khách xác nhận bằng OTP SMS, hoặc thu ngân xác nhận khi khách có mặt (cấu hình được).
- **Dùng chung với website:** cùng bảng `user`, cùng điểm, cùng voucher.
- **Dữ liệu:** `loyalty_ledger` (user_id, order_id, change, reason, balance_after): sổ điểm, không sửa trực tiếp `user.point`.
- **API:** `GET /api/v1/pos/customers?phone=`, `POST /api/v1/pos/customers`, `GET /api/v1/pos/customers/{id}/points`.
- **AC:**
  - Mua 250.000đ thì được +25 điểm.
  - Trả lại hàng trị giá 100.000đ thì bị −10 điểm.
  - Số dư luôn bằng tổng sổ điểm.

### F5. Thanh toán

- **Phương thức (MVP):**
  - **Tiền mặt:** nhập tiền khách đưa, hiện tiền thối. Có nút gợi ý mệnh giá: đúng tiền, 100k, 200k, 500k.
  - **Chuyển khoản QR (VietQR động):**
    - QR chứa sẵn số tiền và nội dung là mã đơn.
    - Xác nhận: thu ngân bấm "đã nhận" (MVP), hoặc tự động qua webhook ngân hàng/cổng thanh toán (giai đoạn sau).
  - **Thẻ:** quẹt trên máy POS của ngân hàng (thiết bị riêng); thu ngân nhập mã chuẩn chi để đối soát.
  - **VNPay QR:** dùng lại tích hợp VNPay. Cần làm xong **A5** (kiểm tra chữ ký `vnp_SecureHash`) trước.
- **Quy tắc:**
  - **Nhiều phương thức cho 1 đơn:** đơn chỉ hoàn tất khi tổng thanh toán đúng bằng số phải trả. Tiền mặt được phép thừa (thối lại); các phương thức khác phải đúng số tiền.
  - **Idempotency:** client gửi `Idempotency-Key` cho mỗi lần thanh toán, nên bấm 2 lần không tạo 2 đơn.
  - **Làm tròn:** VND không có số lẻ. Quy tắc làm tròn tiền mặt (đến 500đ hay 1.000đ) là cấu hình theo chi nhánh.
  - **Trừ kho tại thời điểm hoàn tất thanh toán:** dùng lại `reserveStock` nguyên tử (2 quầy cùng bán món cuối thì chỉ 1 quầy thành công).
- **Dữ liệu:** sửa `payment` để có nhiều dòng mỗi đơn (`method`, `amount`, `received_amount`, `change_amount`, `reference`, `shift_id`).
- **API:** `POST /api/v1/pos/sales` (giỏ hàng + khách + voucher + điểm + danh sách thanh toán) trả về đơn đã hoàn tất kèm dữ liệu in hoá đơn.
- **AC:**
  - Đơn 350.000đ, khách trả 200.000đ tiền mặt + 150.000đ QR thì đơn hoàn tất, có 2 dòng payment, tiền mặt của ca tăng 200.000đ.
  - Gửi cùng `Idempotency-Key` 2 lần thì chỉ có 1 đơn.

### F6. Hoá đơn, biên lai

- **Biên lai in nhiệt** (khổ 80mm hoặc 58mm):
  - Tên và địa chỉ cửa hàng, mã đơn, thời gian, thu ngân, quầy.
  - Từng dòng hàng (tên, SL, đơn giá, giảm), tổng, các phương thức thanh toán, tiền thối.
  - Điểm cộng/dư, chính sách đổi trả, QR tra cứu đơn.
- **In lại** biên lai (ghi audit, trên bản in có chữ "BẢN IN LẠI").
- **Hoá đơn điện tử (giai đoạn sau, nhưng thiết kế sẵn interface `EInvoiceProvider`):**
  - Theo Nghị định 123/2020 và Nghị định 70/2025, hộ/doanh nghiệp đủ điều kiện phải dùng **hoá đơn điện tử khởi tạo từ máy tính tiền**. ⚠ Cần kế toán xác nhận nghĩa vụ cụ thể của cửa hàng.
  - Tích hợp nhà cung cấp (VNPT, Viettel, MISA, ...) qua 1 adapter. Gửi bất đồng bộ sau khi đơn hoàn tất (event `PosSaleCompleted`), có hàng đợi thử lại.
- **AC:**
  - In biên lai trong dưới 2 giây sau khi bấm thanh toán.
  - Trường hợp in lại có ghi trong nhật ký.

### F7. Đổi và trả hàng tại quầy

- **Luồng:**
  1. Quét/nhập mã đơn và chọn dòng, số lượng trả.
  2. Chọn lý do.
  3. Chọn: hoàn tiền (theo phương thức gốc hoặc tiền mặt), **hoặc** đổi sang hàng khác (bù/thối chênh lệch).
- **Quy tắc:**
  - Thời hạn trả (cấu hình, ví dụ 7 ngày).
  - **Sữa đã mở hoặc đã pha thì không nhận trả**, trừ khi lỗi nhà sản xuất (quản lý duyệt).
  - Không trả quá số lượng đã mua (cộng dồn các lần trả trước).
  - Hàng trả về: nhập lại **kho bán được**, hoặc nhập **kho lỗi** (không bán) tuỳ lý do.
  - Trừ điểm đã cộng; voucher đã dùng không hoàn lại (cấu hình).
  - Trả hàng cho đơn mua online được không? Cấu hình được (mặc định: có, nếu cùng hệ thống).
- **Dữ liệu:** `sales_return` và `sales_return_line` (liên kết `order_detail` gốc), các dòng payment âm.
- **API:** `GET /api/v1/pos/sales/{code}/returnable`, `POST /api/v1/pos/returns`.
- **AC:**
  - Mua 3 hộp, trả 2 hộp, sau đó trả tiếp 2 hộp nữa thì lần sau bị từ chối.
  - Hoàn tiền mặt làm giảm tiền dự kiến của ca.

### F8. Kho, nhập hàng, tồn kho, khuyến mãi

Bốn mảng này dùng chung cho **cả website lẫn tại quầy**, nên tách thành nhóm riêng: **K1–K4** ở mục 3A bên dưới.
- **Một hàm trừ kho duy nhất:** web và POS đều gọi nó.
- **Một bộ máy khuyến mãi duy nhất:** web và POS đều gọi nó.

### F9. Sản phẩm: mã vạch, đơn vị tính

- **Mã vạch:**
  - Thêm `sku` (mã nội bộ, duy nhất).
  - Bảng `product_barcode`: một sản phẩm có nhiều mã vạch (EAN-13 của hãng, mã tự in).
- **Đơn vị tính:**
  - Bảng `product_unit` (đơn vị, hệ số quy đổi, giá riêng nếu có, mã vạch riêng), ví dụ 1 thùng = 24 hộp, giá thùng rẻ hơn.
  - Kho luôn tính theo **đơn vị nhỏ nhất**.
- **In tem mã vạch** cho hàng chưa có mã của hãng.
- **AC:**
  - Quét mã của thùng thì thêm 1 thùng, trừ kho 24 hộp.
  - Không thể tạo 2 sản phẩm trùng mã vạch.

### F10. Báo cáo cơ bản

- **Doanh thu:** theo ngày, ca, thu ngân, chi nhánh, phương thức thanh toán, kênh (web/POS).
- **Sản phẩm:** bán chạy, lợi nhuận gộp (giá bán − giá vốn theo lô).
- **Tồn kho:** tồn hiện tại, hàng sắp hết hạn, hàng dưới mức tối thiểu, giá trị tồn.
- **Ca:** chênh lệch tiền theo ca và theo thu ngân.
- **Chống gian lận:** số lần huỷ dòng, huỷ đơn, giảm giá, mở két không bán, in lại, theo nhân viên.
- **Xuất Excel/CSV.**
- **AC:** tổng doanh thu báo cáo ngày khớp tổng các ca trong ngày, và khớp tổng thanh toán.

### F11. Nhật ký và kiểm soát

- Ghi audit các thao tác: huỷ dòng sau khi đã quét, huỷ đơn, giảm giá, duyệt bởi quản lý, mở két, in lại, sửa giá, điều chỉnh kho, đóng ca có chênh lệch.
- Dùng lại mẫu `iam_audit`, hoặc tạo bảng `pos_audit` cùng cấu trúc.

### F12. Thiết bị phần cứng

| Thiết bị | Cách làm (MVP, chạy trên trình duyệt) |
|---|---|
| Máy quét mã vạch | Chế độ bàn phím (keyboard wedge): ô tìm kiếm luôn được focus, nhận "mã + Enter". Không cần driver. |
| Máy in nhiệt | MVP: trang in HTML khổ 80mm + hộp thoại in (đặt máy in mặc định, Chrome kiosk in thẳng). Sau này: QZ Tray hoặc WebUSB/ESC-POS để in thẳng và mở két. |
| Két tiền | Nối qua máy in, mở bằng lệnh ESC/POS (giai đoạn sau). |
| Màn hình phụ cho khách | Cửa sổ thứ 2 đồng bộ giỏ hàng qua `BroadcastChannel` (giai đoạn sau). |

---

## 3A. Kho, nhập hàng, tồn kho, khuyến mãi (dùng chung web + quầy)

### Nguyên tắc chung cho K1–K3

- **Sổ kho là nguồn sự thật.**
  - Mọi thay đổi tồn đều do một **chứng từ** tạo ra: phiếu nhập, đơn bán, phiếu trả, phiếu chuyển, phiếu kiểm kê, phiếu xuất huỷ.
  - Mỗi chứng từ ghi các dòng `stock_movement`. Không ai sửa trực tiếp con số tồn.
- **Chứng từ có vòng đời:** `DRAFT` (nháp, sửa thoải mái, chưa ảnh hưởng tồn) → `CONFIRMED` (ghi sổ, cộng/trừ tồn) → `CANCELLED`.
  - Chứng từ đã ghi sổ không sửa, không xoá.
  - Sai thì tạo chứng từ đảo/điều chỉnh, có liên kết về chứng từ gốc.
- **Đơn vị:** kho luôn tính theo **đơn vị nhỏ nhất** (hộp/lon). Lốc và thùng quy đổi khi nhập/bán (F9).
- **Số lượng tồn có 3 con số** cho mỗi (kho, sản phẩm):
  - `on_hand`: thực có trong kho.
  - `reserved`: đã giữ cho đơn online chưa giao / phiếu chuyển chưa xuất.
  - `available = on_hand − reserved`: số bán được, hiện trên web và POS.
- **Thêm loại chứng từ mới** (ví dụ "xuất dùng nội bộ", "hàng tặng") = thêm 1 giá trị loại + 1 handler, không sửa lõi sổ kho.

### K1. Quản lý kho (nhiều kho, chuyển kho)

- **Kho (`warehouse`):** mã, tên, địa chỉ, chi nhánh sở hữu (có thể không thuộc chi nhánh nào, ví dụ kho tổng), loại.
  - `SALE`: bán được.
  - `DAMAGED`: hàng lỗi/hỏng, không bán.
  - `TRANSIT`: hàng đang chuyển, ảo, do hệ thống tạo.
  - Cờ `is_online_source` (kho cấp hàng cho website) và `allow_negative` (cho bán âm).
- **Quy tắc:**
  - Mỗi chi nhánh có ít nhất 1 kho `SALE`; POS của chi nhánh chỉ bán từ kho của chi nhánh đó.
  - Đúng **1 kho** có `is_online_source` (MVP). Sau này có thể nhiều kho, chọn kho gần khách.
  - Không xoá kho còn tồn hoặc đã có chứng từ; chỉ ngừng hoạt động.
  - Nhân viên chỉ thao tác trên kho của chi nhánh được gán (`inventory:*:branch`), trừ khi có quyền `:all`.
- **Chuyển kho (`stock_transfer`):**
  1. **Tạo phiếu** (`DRAFT`): kho đi, kho đến, danh sách sản phẩm và số lượng (có thể theo lô).
  2. **Gửi duyệt** (tuỳ chọn) → **Xuất kho** (`SHIPPED`): trừ kho đi, cộng kho `TRANSIT`; in phiếu xuất kèm hàng.
  3. **Nhận hàng** (`RECEIVED`): kho đến quét/nhập số thực nhận.
     - Đủ: chuyển hết từ `TRANSIT` sang kho đến.
     - **Thiếu/hỏng:** phần nhận được vào kho đến, phần thiếu ghi "thất thoát khi chuyển" (cần quản lý xác nhận), phần hỏng vào kho `DAMAGED`.
  4. Huỷ được khi còn `DRAFT`; đã xuất thì chỉ có thể "nhận" hoặc "trả về kho đi".
  - Lô và hạn sử dụng đi theo hàng: kho đến nhận đúng lô đã xuất.
- **Dữ liệu:** `warehouse`, `stock_transfer` (code, from_wh, to_wh, status, shipped_at/by, received_at/by, note), `stock_transfer_line` (product_id, batch_id, qty_sent, qty_received, qty_damaged).
- **API:**
  - `GET/POST/PUT /api/v1/warehouses`
  - `POST /api/v1/stock-transfers`, `POST /{id}/ship`, `POST /{id}/receive`, `POST /{id}/cancel`, `GET /api/v1/stock-transfers?status=&from=&to=`
- **Quyền:** `inventory:warehouse:manage`, `inventory:transfer:create`, `inventory:transfer:ship`, `inventory:transfer:receive`.
- **AC:**
  - Chuyển 10 hộp từ kho A sang B: sau khi xuất, A −10, `TRANSIT` +10, B chưa đổi.
  - B nhận 9 hộp và báo 1 hộp móp: B +9, `DAMAGED` +1, `TRANSIT` về 0.
  - Không xuất được quá `available` của kho đi.

### K2. Nhập hàng (nhà cung cấp, đơn đặt hàng, phiếu nhập, giá vốn)

- **Nhà cung cấp (`supplier`):** mã, tên, MST, người liên hệ, SĐT, email, địa chỉ, điều khoản thanh toán (ví dụ 30 ngày), ghi chú, trạng thái.
  - Liên kết **sản phẩm ↔ nhà cung cấp** (`supplier_product`): mã hàng phía NCC, giá nhập gần nhất, số lượng đặt tối thiểu, thời gian giao (ngày).
- **Đơn đặt hàng NCC (`purchase_order`), tuỳ chọn, cho shop muốn theo dõi đặt hàng:**
  - `DRAFT` → `SENT` (gửi NCC, in/xuất PDF) → `PARTIALLY_RECEIVED` → `RECEIVED` / `CANCELLED`.
  - **Gợi ý đặt hàng:** sản phẩm có `available` dưới mức tối thiểu thì gợi ý số lượng = mức tối đa − tồn − đang đặt (K3).
- **Phiếu nhập (`goods_receipt`):** tạo từ PO (nhận một phần được) hoặc nhập trực tiếp không cần PO.
  - **Dòng hàng:** sản phẩm, đơn vị nhập (thùng → quy đổi), số lượng, **đơn giá nhập**, chiết khấu dòng, **số lô, ngày sản xuất, hạn sử dụng**.
  - **Chi phí khác** (vận chuyển, bốc xếp): phân bổ vào giá vốn từng dòng theo giá trị.
  - Thuế VAT đầu vào (ghi nhận để báo cáo), số hoá đơn NCC.
  - **Ghi sổ** (`CONFIRMED`): cộng tồn theo lô vào kho nhận, cập nhật giá vốn, cập nhật số đã nhận của PO.
- **Quy tắc:**
  - Sữa và đồ ăn dặm **bắt buộc nhập hạn sử dụng**; có cờ `track_expiry` theo sản phẩm hoặc danh mục.
  - Không nhận lô đã hết hạn. Lô còn dưới N ngày (cấu hình) thì cảnh báo và cần quản lý xác nhận.
  - Nhận vượt số lượng PO: cảnh báo, cho phép theo cấu hình.
  - **Trả hàng NCC** (`purchase_return`): xuất trả theo lô (hàng lỗi, cận date), trừ tồn, ghi giảm công nợ.
- **Giá vốn:**
  - MVP dùng **bình quân gia quyền di động** theo sản phẩm, toàn hệ thống hoặc theo kho (quyết định ở mục 7):
    `giá vốn mới = (tồn × giá vốn cũ + SL nhập × giá nhập) / (tồn + SL nhập)`.
  - Ngoài ra lưu **giá nhập theo lô** để sau này tính lãi theo lô / FEFO chính xác hơn.
  - Đơn bán chốt giá vốn tại thời điểm bán (`order_detail.cost_price`) để báo cáo lãi gộp không bị đổi về sau.
- **Công nợ NCC (giai đoạn sau):** phiếu nhập tạo khoản phải trả; phiếu chi trả NCC; báo cáo công nợ theo tuổi nợ.
- **Dữ liệu:** `supplier`, `supplier_product`, `purchase_order` + `_line`, `goods_receipt` + `_line` (… `batch_id`, `unit_cost`, `allocated_cost`), `purchase_return` + `_line`, `stock_batch` (product_id, lot_no, mfg_date, expiry_date, unit_cost, supplier_id), `product_cost` (product_id, [warehouse_id], avg_cost, updated_at).
- **API:**
  - `GET/POST/PUT /api/v1/suppliers`
  - `/api/v1/purchase-orders` (+ `/{id}/send`, `/{id}/cancel`, `GET /suggestions?warehouseId=`)
  - `/api/v1/goods-receipts` (+ `/{id}/confirm`)
  - `/api/v1/purchase-returns`
- **Quyền:** `inventory:supplier:manage`, `inventory:po:create`, `inventory:po:approve`, `inventory:receipt:create`, `inventory:receipt:confirm`, `inventory:cost:read` (xem giá vốn; thu ngân thường **không** có).
- **AC:**
  - Tồn 10 hộp giá vốn 300.000đ, nhập 20 hộp giá 330.000đ: giá vốn mới 320.000đ.
  - PO 100 hộp, nhận lần 1 60 hộp: PO `PARTIALLY_RECEIVED`, còn chờ 40.
  - Phiếu nhập sữa thiếu hạn sử dụng thì không ghi sổ được.
  - Người không có `inventory:cost:read` không thấy giá vốn trong bất kỳ API nào.

### K3. Tồn kho (tồn theo kho, kiểm kê, cảnh báo, lịch sử xuất nhập)

- **Xem tồn:**
  - Theo kho, theo sản phẩm, theo lô (hạn sử dụng).
  - Hiện `on_hand`, `reserved`, `available`, giá trị tồn (nếu có quyền xem giá vốn).
  - Lọc: danh mục, NCC, sắp hết, sắp hết hạn, tồn âm, không bán được trong N ngày (hàng chậm luân chuyển).
- **Lịch sử xuất nhập (thẻ kho):** mỗi sản phẩm × kho có danh sách `stock_movement` theo thời gian.
  - Mỗi dòng: loại, chứng từ (bấm mở được), số lượng ±, **tồn sau giao dịch**, người làm, lô.
  - Tồn đầu kỳ + nhập − xuất = tồn cuối kỳ, khớp cho mọi khoảng thời gian.
- **Kiểm kê (`stock_count`):**
  1. **Tạo phiếu:** toàn kho hoặc một phần (theo danh mục, vị trí, danh sách sản phẩm).
     - Chế độ **đếm mù**: nhân viên không thấy số trên hệ thống.
  2. **Đếm:** quét mã vạch hoặc nhập; nhiều người đếm cùng lúc, cộng dồn; theo lô nếu sản phẩm theo dõi hạn.
  3. **Đối chiếu:** hệ thống chốt tồn sổ sách tại **thời điểm bắt đầu đếm**. Hàng bán trong lúc đếm được tính bù, không làm sai chênh lệch.
  4. **Duyệt:** quản lý xem chênh lệch (số lượng và giá trị) và ghi lý do từng dòng → ghi sổ thành phiếu điều chỉnh.
  - Chênh lệch giá trị vượt ngưỡng cần quyền cao hơn (`inventory:count:approve:large`).
- **Điều chỉnh / xuất huỷ (`stock_adjustment`):** hàng vỡ, hết hạn, mất, dùng thử. Bắt buộc lý do (danh sách cấu hình được) và ghi sổ ngay; hàng hết hạn xuất huỷ theo lô.
- **Cảnh báo:**
  - **Sắp hết hàng:** `available ≤ min_stock`. `min_stock` và `max_stock` đặt theo sản phẩm × kho; mặc định lấy theo danh mục.
  - **Sắp hết hạn:** lô còn ≤ N ngày (mặc định 30; cấu hình theo danh mục). **Đã hết hạn:** tự chặn bán lô đó.
  - **Tồn âm:** khi kho có `allow_negative`.
  - **Hàng chậm luân chuyển:** không bán trong 60 ngày.
  - Hiện trên dashboard, kèm thông báo hằng ngày qua job (dùng module `notification`). Không gửi lặp lại cùng một cảnh báo mỗi ngày nếu không có gì mới.
- **Giữ hàng cho đơn online (`reserved`):**
  - Đơn web đặt thành công: `reserved` +.
  - Đơn giao (xuất kho): `on_hand` −, `reserved` −.
  - Huỷ đơn: `reserved` −.
  - Như vậy POS không bán mất hàng đã hứa với khách online.
- **Dữ liệu:** `stock_level` (warehouse_id, product_id, batch_id NULL được, on_hand, reserved, `[version]`), `stock_movement` (id, warehouse_id, product_id, batch_id, qty, balance_after, type, ref_type, ref_id, unit_cost, created_by, created_at), `stock_count` + `_line` (system_qty, counted_qty, diff, reason), `stock_adjustment` + `_line`, `stock_threshold` (warehouse_id, product_id, min, max).
- **API:**
  - `GET /api/v1/stock?warehouseId=&q=&filter=low|expiring|negative|slow`
  - `GET /api/v1/stock/{productId}/movements?warehouseId=&from=&to=`
  - `/api/v1/stock-counts` (+ `/{id}/lines`, `/{id}/submit`, `/{id}/approve`)
  - `/api/v1/stock-adjustments`
  - `PUT /api/v1/stock/thresholds`
  - `GET /api/v1/stock/alerts`
- **Quyền:** `inventory:read:branch|all`, `inventory:count:create`, `inventory:count:approve`, `inventory:count:approve:large`, `inventory:adjust`, `inventory:threshold:manage`.
- **AC:**
  - Thẻ kho của mọi sản phẩm: tồn cuối = tồn đầu + Σ nhập − Σ xuất, và bằng `stock_level.on_hand`. Có test tự động kiểm tra bất biến này.
  - Bắt đầu kiểm kê khi sổ có 50, trong lúc đếm bán 2, đếm được 48: chênh lệch = 0.
  - Đơn online giữ 3 trong 5 hộp: POS chỉ thấy `available` = 2.
  - Lô hết hạn hôm qua: quét mã tại quầy bị báo "đã hết hạn", không cho bán.

### K4. Khuyến mãi (chạy cho cả online lẫn tại quầy)

Hiện tại chỉ có **voucher** (mã giảm giá nhập tay). Bổ sung **chương trình khuyến mãi tự động**; voucher trở thành một kiểu kích hoạt của cùng bộ máy.

- **Chương trình (`promotion`):**
  - **Thông tin chung:** tên, mô tả, trạng thái (`DRAFT` / `SCHEDULED` / `ACTIVE` / `PAUSED` / `ENDED`), ưu tiên, thời gian bắt đầu–kết thúc.
  - **Phạm vi áp dụng:**
    - **Kênh:** WEB, POS hoặc cả hai.
    - **Chi nhánh:** tất cả hoặc danh sách.
    - **Khung giờ / ngày trong tuần** (ví dụ giờ vàng 9–11h thứ 7).
    - **Khách:** tất cả, thành viên, hạng thành viên, khách mới, sinh nhật trong tháng.
  - **Cách kích hoạt:** tự động (đủ điều kiện là áp) hoặc cần mã (voucher: mã chung hoặc mã riêng 1 lần cho từng khách).
  - **Giới hạn:**
    - Tổng ngân sách hoặc tổng lượt dùng.
    - Lượt dùng mỗi khách.
    - Số lượng tối đa mỗi đơn (ví dụ tối đa 2 sản phẩm giá sốc / đơn).
- **Loại khuyến mãi (MVP, mỗi loại là 1 class `PromotionRule`; thêm loại mới không sửa bộ máy):**

  | Loại | Ví dụ | Điều kiện | Kết quả |
  |---|---|---|---|
  | Giảm giá sản phẩm | Sữa Meiji giảm 10% | Sản phẩm / danh mục / thương hiệu | Giảm % hoặc số tiền, hoặc **giá cố định** trên từng dòng |
  | Giảm theo đơn | Đơn từ 500k giảm 50k | Tạm tính ≥ X (có thể chỉ tính nhóm hàng nhất định) | Giảm % (có trần) / số tiền trên đơn |
  | Mua X tặng Y | Mua 2 lon tặng 1 bình | Mua đủ SL sản phẩm X | Tặng Y (giá 0, **có trừ kho**) hoặc giảm % cho Y |
  | Giảm theo số lượng (bậc thang) | Mua 3 giảm 5%, mua 6 giảm 10% | SL một sản phẩm/nhóm | Giảm theo bậc |
  | Combo | Sữa + bình = 399k | Đủ các món trong combo | Giá combo, phân bổ xuống từng dòng |
  | Miễn phí vận chuyển | Đơn từ 300k freeship | Chỉ kênh WEB | Giảm phí ship |
  | Giảm giá cận date | Lô còn < 30 ngày giảm 30% | Theo lô / hạn sử dụng | Giảm trên dòng của lô đó (cần K3) |

- **Bộ máy tính khuyến mãi (`PromotionEngine`), dùng chung web và POS:**
  - **Đầu vào:** giỏ hàng (sản phẩm, SL, lô nếu có), kênh, chi nhánh, khách, thời điểm, mã voucher đã nhập.
  - **Đầu ra:** danh sách khuyến mãi được áp, giảm giá trên từng dòng, giảm trên đơn, hàng tặng, khuyến mãi "sắp đủ điều kiện" (ví dụ "mua thêm 80k để được giảm 50k", hiện cho khách) và tổng tiền.
  - **Quy tắc kết hợp:**
    - Mỗi chương trình có `stackable` (cộng dồn được hay không) và `priority`.
    - Thứ tự tính: **giảm dòng → giảm combo/bậc → giảm đơn → voucher → điểm**.
    - Một dòng chỉ nhận **1** khuyến mãi dòng không cộng dồn; chọn cái có lợi nhất cho khách.
    - Giảm tối đa không vượt giá trị dòng/đơn; không bao giờ ra số âm.
    - Phần giảm trên đơn được **phân bổ** xuống từng dòng theo tỉ lệ giá trị, để trả hàng một phần hoàn đúng số tiền.
  - **Server luôn tính lại** khi đặt đơn / thanh toán; client chỉ hiển thị kết quả `quote`.
  - **Chốt tại thời điểm bán:** lưu khuyến mãi đã áp vào đơn (`order_promotion`, `order_detail.discount_amount`). Sửa hoặc tắt chương trình sau đó không làm đổi đơn cũ.
  - **Lượt dùng và ngân sách:** trừ nguyên tử khi đơn hoàn tất (như cách trừ kho); trả lại khi huỷ đơn. Hai đơn cùng lấy lượt cuối thì chỉ 1 đơn được.
- **Trả hàng có khuyến mãi:**
  - Hoàn theo số tiền thực trả đã phân bổ của dòng.
  - Trả một phần làm đơn không còn đủ điều kiện giảm đơn: MVP **không truy thu**, hoàn theo phân bổ (cấu hình được).
  - Trả hàng chính của "mua X tặng Y": phải trả cả hàng tặng, hoặc trừ giá trị hàng tặng.
- **Quản trị:**
  - Tạo chương trình qua **form theo loại** (low-code: chọn loại → form điều kiện/kết quả tương ứng).
  - **Xem trước** trên một giỏ hàng mẫu.
  - Nhân bản chương trình; lên lịch; tạm dừng ngay.
  - Báo cáo hiệu quả: số đơn, doanh thu, tổng tiền giảm, chi phí hàng tặng, lượt dùng còn lại.
  - **Cảnh báo xung đột:** 2 chương trình cùng phạm vi, cùng sản phẩm, trùng thời gian.
- **Chuyển từ voucher hiện tại:** migration chuyển mỗi `voucher` thành `promotion` loại "giảm theo đơn" + kích hoạt bằng mã. API `/voucher/**` cũ vẫn chạy (gọi sang bộ máy mới) cho đến khi FE đổi xong.
- **Dữ liệu:** `promotion` (… `type`, `channels`, `stackable`, `priority`, `budget`, `budget_used`, `usage_limit`, `usage_count`, `per_customer_limit`, `config` JSON cho điều kiện/kết quả riêng của từng loại, `[version]`), `promotion_target` (promotion_id, target_type PRODUCT/CATEGORY/SUBCATEGORY/BRAND, target_id, role CONDITION/REWARD), `promotion_branch`, `promotion_code` (code, promotion_id, assigned_user_id, used_at, chỉ dùng cho mã riêng), `promotion_usage` (promotion_id, order_id, user_id, discount_amount), `order_promotion`.
- **API:**
  - `GET/POST/PUT /api/v1/promotions`, `POST /{id}/activate|pause|duplicate`, `GET /{id}/report`
  - `POST /api/v1/promotions/preview` (giỏ mẫu → kết quả)
  - `POST /api/v1/promotions/codes/generate` (sinh N mã riêng)
  - `GET /api/v1/promotions/applicable?productId=` (web hiện nhãn "Giảm 10%")
  - Web `checkout/quote` và POS `carts/quote` đều gọi `PromotionEngine`.
- **Quyền:** `promotion:read`, `promotion:manage`, `promotion:activate`, `promotion:report`.
- **AC:**
  - Sữa A 400k giảm 10% + đơn từ 500k giảm 50k, cộng dồn được: giỏ 2 hộp A có tạm tính 800k → giảm dòng 80k → 720k → giảm đơn 50k → **670k**. Web và POS cho ra cùng con số.
  - "Mua 2 tặng 1 bình": giỏ 2 lon thì tự thêm 1 bình giá 0 và trừ kho bình.
  - Chương trình chỉ kênh POS: không áp trên web.
  - Chương trình còn 1 lượt, 2 đơn thanh toán cùng lúc: chỉ 1 đơn được giảm, đơn kia nhận báo giá mới.
  - Tắt chương trình sau khi bán: đơn cũ giữ nguyên số tiền; trả hàng đơn cũ hoàn đúng theo phân bổ đã chốt.
  - Thêm loại khuyến mãi mới chỉ cần thêm 1 class `PromotionRule` và 1 form; test cũ vẫn xanh.

---

## 4. Ngoài MVP (làm sau)

- **Bán khi mất mạng:**
  - Lưu tạm đơn trong IndexedDB, mã đơn sinh từ client (UUID, có tiền tố quầy), đồng bộ lại khi có mạng.
  - Phần khó là xung đột tồn kho: chấp nhận bán âm rồi điều chỉnh sau.
- Khuyến mãi nâng cao ngoài K4: bảng giá riêng theo chi nhánh, hạng thành viên tự động, flash sale có đếm ngược và giới hạn số lượng.
- Đặt hàng online nhận tại cửa hàng (click & collect), giữ hàng tại chi nhánh.
- Công nợ khách sỉ, công nợ nhà cung cấp (K2), tự gửi đơn đặt hàng NCC khi dưới mức tối thiểu (K2 mới chỉ gợi ý).
- Tự động xác nhận chuyển khoản qua webhook ngân hàng (Casso, SePay, PayOS...).
- App mobile cho kiểm kê bằng camera.

---

## 5. Kiến trúc

### 5.1 Module mới (theo modular monolith hiện tại)

| Module | Sở hữu | Phụ thuộc |
|---|---|---|
| `branch` | Chi nhánh, quầy, `staff_branch` | `shared` |
| `inventory` | K1–K3: kho, chuyển kho, tồn, lô, sổ kho, kiểm kê, điều chỉnh, cảnh báo | `catalog` (đọc sản phẩm), `branch` |
| `purchasing` | K2: nhà cung cấp, đơn đặt hàng NCC, phiếu nhập, trả NCC, giá vốn | `inventory` (ghi sổ qua API của inventory), `catalog` |
| `promotion` | K4: chương trình khuyến mãi, `PromotionEngine`, mã, lượt dùng; thay dần module `voucher` | `catalog` (đọc sản phẩm/danh mục); web và POS gọi vào |
| `pos` | Ca, két, bán tại quầy, giữ đơn, trả hàng, in | `order`, `inventory`, `payment`, `promotion`, `branch` |
| `loyalty` | Sổ điểm, quy tắc tích/dùng điểm | Chỉ nghe event (`OrderCompleted`, `ReturnCompleted`) |
| `report` | Báo cáo (đọc, có thể dùng view hoặc bảng tổng hợp) | Đọc dữ liệu các module |

### 5.2 Dùng lại luồng đặt hàng: một use case, nhiều kênh

Hiện tại `OrderService.placeOrder` dành cho web. Tách ra một lõi chung, mỗi kênh khác nhau ở **chính sách**:

```
PlaceOrder (lõi chung): chuẩn hoá giỏ → tính giá → voucher/điểm → trừ kho → lưu đơn + payment → event
        │
        ├── WebChannelPolicy: kho online, trạng thái "Chờ xác nhận", 1 payment, giao hàng
        └── PosChannelPolicy: kho chi nhánh + FEFO, trạng thái "Hoàn tất" ngay, nhiều payment, gắn ca/quầy/thu ngân
```

Thêm kênh mới sau này (ví dụ sàn TMĐT) thì chỉ thêm 1 policy, không sửa lõi.

### 5.3 Thay đổi bảng `[order]` (migration mới)

- Thêm cột:
  - `channel` (`WEB` / `POS`), `branch_id`, `register_id`, `shift_id`, `cashier_id`.
  - `subtotal`, `discount_total`, `points_used`, `points_earned`.
- Thêm trạng thái `COMPLETED` ("Hoàn tất") cho đơn tại quầy.
- `payment`: cho phép nhiều dòng mỗi đơn; thêm `received_amount`, `change_amount`, `shift_id`.
- Đơn POS có thể không có khách (khách lẻ): `user_id` NULL, không cần địa chỉ giao.

### 5.4 Event (dùng cơ chế sau commit đang có)

| Event | Ai nghe |
|---|---|
| `PosSaleCompleted` | `loyalty` (cộng điểm), hoá đơn điện tử, `report` |
| `SalesReturnCompleted` | `loyalty` (trừ điểm), hoá đơn điều chỉnh, `report` |
| `StockBelowMinimum` | Thông báo cho quản lý |
| `BatchNearExpiry` | Job chạy hằng ngày, thông báo |
| `GoodsReceiptConfirmed` | `inventory` cập nhật giá vốn, `report` |
| `StockTransferShipped` / `Received` | Thông báo cho kho đến / kho đi |
| `PromotionBudgetExhausted` | Tự chuyển chương trình sang `ENDED`, báo quản trị |

---

## 6. Yêu cầu phi chức năng

- **Tốc độ:**
  - Tra mã vạch dưới 200ms. Màn hình bán tải toàn bộ danh sách sản phẩm của chi nhánh vào bộ nhớ trình duyệt lúc mở ca, rồi cập nhật dần.
  - Thanh toán đến in xong dưới 2 giây.
- **Đúng dữ liệu:**
  - Tiền là `BigDecimal`, VND không có số lẻ.
  - Tồn kho trừ nguyên tử; sổ kho và sổ điểm chỉ thêm dòng, không sửa.
  - Mọi thanh toán có idempotency key.
- **Đồng thời:**
  - Nhiều quầy cùng bán: test 2 quầy cùng bán sản phẩm còn 1 (như `StockConcurrencyTest`).
  - Đóng ca khi đang có giao dịch thì phải chờ giao dịch xong.
- **Bảo mật:**
  - Mọi API `pos/*` cần đăng nhập và quyền.
  - PIN quản lý được hash, khoá tạm khi nhập sai 5 lần.
  - Phiên POS tự khoá màn hình sau N phút không dùng.
- **Audit:** đủ các thao tác ở F11.
- **Thời gian:** lưu UTC, hiển thị giờ Việt Nam; "ngày kinh doanh" tính theo ca, không theo nửa đêm (ca có thể qua 0h).
- **Test:**
  - Mỗi quy tắc ở mục 3 có ít nhất 1 test.
  - Endpoint mới tự được kiểm tra bởi `EndpointSecurityCoverageTest`.

---

## 7. Quyết định cần chốt trước khi làm

| # | Câu hỏi | Gợi ý mặc định |
|---|---|---|
| 1 | Có mấy cửa hàng? Sắp mở thêm không? | Thiết kế nhiều chi nhánh từ đầu (chi phí thêm ít, đổi về sau rất đắt) |
| 2 | Website bán từ kho nào? | 1 kho được chỉ định (kho tổng hoặc chi nhánh chính); "tồn bán online" = tồn kho đó |
| 3 | Quản lý **lô và hạn sử dụng** ngay từ đầu? | **Có.** Sữa bắt buộc phải theo dõi hạn; thêm sau phải chuyển đổi dữ liệu tồn cũ |
| 4 | Đơn vị tính (lon, lốc, thùng)? | Có, kho tính theo đơn vị nhỏ nhất |
| 5 | Hoá đơn điện tử: có bắt buộc? Nhà cung cấp nào? | Hỏi kế toán; MVP in biên lai, làm sẵn interface, tích hợp ở giai đoạn sau |
| 6 | Thanh toán thẻ: máy POS ngân hàng riêng hay tích hợp? | Máy riêng, thu ngân nhập mã chuẩn chi |
| 7 | Chuyển khoản: thu ngân tự xác nhận hay tự động qua webhook? | MVP: thu ngân bấm xác nhận; sau đó làm webhook |
| 8 | Màn hình POS: trang trong React hiện có hay app riêng? | Route riêng `/pos` trong cùng React app, layout toàn màn hình, tối ưu bàn phím |
| 9 | Có cần bán khi mất mạng? | MVP: không (yêu cầu mạng ổn định); làm ở giai đoạn sau nếu cần |
| 10 | Quy tắc điểm: tỉ lệ tích/đổi, hạn điểm? | 10.000đ = 1 điểm, 1 điểm = 1.000đ, tối đa 50% đơn, không hết hạn |
| 11 | Chính sách đổi trả: số ngày, điều kiện? | 7 ngày, hàng chưa mở, có biên lai |
| 12 | Có cho bán âm kho? | Không (cấu hình được theo chi nhánh) |
| 13 | Giá vốn tính theo cách nào, chung toàn hệ thống hay theo từng kho? | Bình quân gia quyền di động, chung toàn hệ thống; vẫn lưu giá nhập theo lô |
| 14 | Có dùng đơn đặt hàng NCC (PO) không, hay chỉ cần phiếu nhập? | MVP: chỉ phiếu nhập; PO làm sau nếu cần theo dõi hàng đặt |
| 15 | Kiểm kê có cần dừng bán không? | Không: chốt sổ lúc bắt đầu đếm và tính bù hàng bán trong lúc đếm |
| 16 | Khuyến mãi có cộng dồn với voucher và điểm không? | Theo cờ `stackable` của từng chương trình; mặc định chỉ khuyến mãi dòng cộng với voucher |
| 17 | Hàng tặng có trừ kho và có tính giá vốn không? | Có cả hai, để báo cáo lãi gộp đúng |

---

## 8. Lộ trình đề xuất

| Giai đoạn | Nội dung | Kết quả kiểm chứng |
|---|---|---|
| **P0 Nền tảng** | **L1 biến thể + `product_type` + `setting`** (PLATFORM_PLAN), F1 chi nhánh/quầy, F9 SKU/mã vạch/đơn vị, lõi K1+K3 (kho theo chi nhánh, `stock_level`, `stock_movement`), chuyển `product.quantity` sang kho; tách `PlaceOrder` thành lõi + `WebChannelPolicy` (web chạy như cũ) | Toàn bộ test web cũ vẫn xanh; tổng sổ kho bằng tồn; quét mã ra đúng sản phẩm |
| **P1 Bán hàng cơ bản** | F2 ca/két, F3 màn hình bán, F5 tiền mặt + QR (xác nhận tay) + nhiều phương thức, F6 biên lai in HTML, quyền `pos:*` | Bán trọn 1 ca thật: mở ca, bán 20 đơn, đóng ca, chênh lệch bằng 0; 2 quầy bán món cuối thì chỉ 1 thành công |
| **P2 Khách hàng và đổi trả** | F4 khách và điểm, F7 đổi/trả, duyệt bởi quản lý (PIN), F11 audit, F10 báo cáo doanh thu/ca | Trả hàng làm điểm và tiền ca đúng; báo cáo ngày khớp tổng các ca |
| **P3 Kho đầy đủ** | K1 nhiều kho + chuyển kho; K2 nhà cung cấp, phiếu nhập theo lô/HSD, giá vốn bình quân, trả NCC; K3 thẻ kho, kiểm kê, điều chỉnh/xuất huỷ, `reserved` cho đơn online, cảnh báo; FEFO; báo cáo tồn và lãi gộp | Bất biến thẻ kho luôn đúng; bán tự trừ lô hết hạn trước; kiểm kê khi đang bán vẫn ra chênh lệch đúng; giá vốn bình quân đúng công thức |
| **P3b Khuyến mãi** | K4: `PromotionEngine` + 4 loại đầu (giảm sản phẩm, giảm đơn, mua X tặng Y, bậc thang), chuyển voucher cũ sang, form tạo theo loại, xem trước, báo cáo hiệu quả; sau đó combo, giờ vàng, cận date | Web và POS ra cùng một số tiền cho cùng giỏ hàng; lượt cuối chỉ 1 đơn được; trả hàng hoàn đúng theo phân bổ |
| **P3c Đa ngành** | Xem `docs/plans/PLATFORM_PLAN.md` mục 8 (L5 KDS và in theo khu vực, bảng giá theo kênh, mẫu ngành) | Dựng một quán cà phê chỉ bằng giao diện admin và bán trọn 1 ca |
| **P4 Mở rộng** | Hoá đơn điện tử, VNPay QR (sau A5), webhook chuyển khoản, in ESC/POS + két, màn hình phụ, bán offline | Theo từng tính năng |

**Phụ thuộc vào việc đang dở:**
- **A5** (kiểm tra chữ ký VNPay) phải xong trước khi dùng VNPay ở quầy.
- **A4** (lấy userId từ JWT) đã có `CurrentUser`; POS dùng luôn để gắn thu ngân.
