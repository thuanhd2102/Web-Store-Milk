# Plan: Nền tảng bán hàng đa ngành, cấu hình bằng quyền admin

> **Yêu cầu:** sau này mở thêm ngành khác (ví dụ **quán cà phê**) thì quy trình vẫn chạy được, **không sửa code**, chỉ cần admin cấu hình trên giao diện. Chỉ phải viết code khi ngành đó có nghiệp vụ đặc thù thật sự (ví dụ sơ đồ bàn của nhà hàng).
>
> Đọc cùng: `docs/plans/POS_PLAN.md` (bán tại quầy, kho, khuyến mãi), `docs/guides/IAM.md` (phân quyền, đã làm).

---

## 1. Nguyên tắc: lõi cấu hình được + module ngành cắm thêm

```
┌──────────────────────── Module ngành (code riêng, bật/tắt) ────────────────────────┐
│  Nhà hàng: sơ đồ bàn, ghép/tách bàn     Spa/phòng khám: lịch hẹn     Nhà thuốc: ...  │
└──────────────────────────────────────────┬─────────────────────────────────────────┘
                                           │ dùng extension point của lõi
┌──────────────────────── Lõi (một bộ code, mọi ngành dùng chung) ───────────────────┐
│ Sản phẩm/biến thể · Tuỳ chọn (topping) · Công thức/định lượng · Kho · Giá/khuyến mãi │
│ Kênh bán · Quy trình đơn (trạng thái, bước chế biến) · Thanh toán · In · Khách/điểm  │
│ Phân quyền (iam) · Cài đặt · Mẫu ngành (template)                                    │
└─────────────────────────────────────────────────────────────────────────────────────┘
```

Chia việc theo 3 mức:

| Mức | Ai làm | Ví dụ |
|---|---|---|
| **Cấu hình** | Admin trên giao diện | Thêm món, size, topping, công thức, quy trình đơn, máy in theo khu vực, khuyến mãi giờ vàng, role, quyền |
| **Adapter** | Lập trình viên, 1 class theo interface có sẵn | Thêm cổng thanh toán MoMo, đơn vị giao hàng, sàn Shopee, hoá đơn điện tử |
| **Module ngành** | Lập trình viên, module mới dùng extension point | Sơ đồ bàn, lịch hẹn, đơn thuốc |

**Phép thử của thiết kế:** mở quán cà phê bằng mức 1 (chỉ cấu hình), rồi dần nâng cấp bằng mức 3 (module bàn) khi cần phục vụ tại bàn.

---

## 2. Thử thiết kế với quán cà phê: cần những gì?

| Nhu cầu quán cà phê | Có trong plan hiện tại? | Bổ sung vào lõi (tổng quát, ngành khác cũng dùng) |
|---|---|---|
| Món có size S/M/L, giá khác nhau | ❌ (sản phẩm chưa có biến thể) | **Biến thể** (L1) |
| Topping, thêm shot, mức đường, mức đá, nóng/lạnh | ❌ | **Nhóm tuỳ chọn (modifier)** (L2), cũng dùng cho pizza, trà sữa, in áo |
| Bán 1 ly latte thì trừ 18g cà phê + 150ml sữa + 1 ly + 1 nắp | ❌ (chỉ trừ chính món đó) | **Công thức / định lượng (BOM)** (L3), cũng dùng cho tiệm bánh, quà tặng combo |
| Gọi món → thanh toán → pha chế → gọi số → giao khách | ❌ (chỉ có luồng giao hàng online) | **Quy trình đơn cấu hình được** (L4) + **màn hình pha chế / bếp** (L5) |
| Phiếu pha chế in ở quầy bar, đồ ăn in ở bếp | ❌ | **Khu vực chế biến + định tuyến in** (L5) |
| Mang đi / tại chỗ / giao hàng (GrabFood, ShopeeFood) | Một phần (có kênh WEB/POS) | **Kênh bán + loại phục vụ là dữ liệu** (L6) |
| Số thứ tự / thẻ rung gọi khách | ❌ | Trường "số gọi món" sinh theo ngày, nằm trong L4 |
| Giờ vàng giảm giá, mua 2 tặng 1 | ✅ K4 khuyến mãi (khung giờ, mua X tặng Y) | — |
| Tích điểm, thẻ thành viên | ✅ F4 | — |
| Ca, két tiền, đối soát | ✅ F2 | — |
| Nhập nguyên liệu, kiểm kê, hao hụt | ✅ K2, K3 | Thêm **đơn vị đo** g/ml/kg/l và quy đổi (L3) |
| Tiền tip | ❌ | Một loại dòng thanh toán (L7) |
| Phục vụ tại bàn, sơ đồ bàn, ghép/tách bàn | ❌ | **Không đưa vào lõi**: module ngành "nhà hàng" (mục 4) |

Như vậy chỉ cần thêm **7 khối tổng quát (L1–L7)** vào lõi là quán cà phê chạy được bằng cấu hình, và chính các khối đó cũng phục vụ tiệm bánh, trà sữa, quán ăn mang đi, shop quà tặng.

---

## 3. Các khối lõi cần bổ sung (đặc tả)

### L1. Sản phẩm → biến thể (SKU)

- **Mô hình:**
  - `product` (sản phẩm cha: tên, mô tả, ảnh, danh mục, loại sản phẩm).
  - `product_variant` (SKU: tên biến thể, giá, mã vạch, theo dõi kho).
  - Sản phẩm không có biến thể thì có đúng 1 biến thể mặc định, nên code chỉ có **một đường đi**.
- **Trục biến thể do admin đặt:** size (S/M/L), dung tích (400g/900g), màu... Hệ thống sinh tổ hợp biến thể; admin tắt bớt tổ hợp không bán.
- **Kho, giá, mã vạch, dòng đơn hàng đều gắn vào `variant_id`.**
- **Loại sản phẩm (`product_type`):**

  | Loại | Trừ kho | Ví dụ |
  |---|---|---|
  | `STOCKED` | Trừ chính nó | Hộp sữa, chai nước đóng sẵn |
  | `RECIPE` | Trừ theo công thức (L3) | Ly cà phê, bánh mì kẹp |
  | `BUNDLE` | Trừ từng món con | Combo quà tặng |
  | `SERVICE` | Không | Phí giao hàng, dịch vụ gói quà |
  | `INGREDIENT` | Có, nhưng không bán trực tiếp (ẩn khỏi menu) | Hạt cà phê, sữa tươi, ly nhựa |

- **Cách theo dõi kho theo biến thể:** `NONE` / `QUANTITY` / `LOT_EXPIRY` / `SERIAL`. Sữa dùng `LOT_EXPIRY`, ly cà phê dùng `NONE` (vì trừ nguyên liệu).
- **AC:**
  - Tạo "Bạc xỉu" có size M/L với giá 29k/35k: POS hiện 2 lựa chọn.
  - Sản phẩm sữa cũ sau migration có 1 biến thể mặc định; web, đơn và kho chạy như trước.

### L2. Nhóm tuỳ chọn (modifier)

- **Nhóm tuỳ chọn** (`modifier_group`): tên ("Mức đường"), **bắt buộc hay không**, **chọn tối thiểu/tối đa** (chọn 1, chọn 0–3...), thứ tự hiển thị.
- **Tuỳ chọn** (`modifier_option`): tên ("Thêm shot"), **giá cộng thêm** (có thể 0 hoặc khác nhau theo size), **trừ kho thêm** (thêm shot thì trừ thêm 18g cà phê), mặc định chọn sẵn hay không, còn bán hay hết.
- Gán nhóm cho sản phẩm hoặc cả danh mục; một nhóm dùng lại cho nhiều món ("Mức đá" cho mọi đồ uống lạnh).
- Dòng đơn hàng lưu **ảnh chụp** các tuỳ chọn đã chọn (tên, giá tại thời điểm bán), để sửa menu không làm đổi đơn cũ.
- Hai ly cùng món nhưng khác tuỳ chọn là **2 dòng khác nhau**; cùng món cùng tuỳ chọn thì cộng số lượng.
- **AC:**
  - Latte L + thêm shot (+10k) + ít đá: dòng đơn = 45k + 10k, phiếu pha chế in đủ tuỳ chọn.
  - Nhóm "Mức đường" bắt buộc chọn 1: không thêm vào giỏ được nếu chưa chọn.

### L3. Công thức / định lượng (BOM) và đơn vị đo

- `recipe` gắn với biến thể (và với tuỳ chọn nếu có), gồm các dòng: nguyên liệu (biến thể loại `INGREDIENT`), số lượng, đơn vị.
- **Đơn vị đo và quy đổi:** g, kg, ml, l, cái, hộp; quy đổi đơn vị nhập → đơn vị dùng (1 bao 1kg = 1000g; 1 hộp sữa 1l = 1000ml).
- **Khi bán:** trừ kho nguyên liệu theo công thức × số lượng, cộng phần của tuỳ chọn. Dùng chung hàm trừ kho nguyên tử và sổ kho của K3, với chứng từ "bán" trỏ về dòng đơn.
- **Giá vốn món** = tổng (định lượng × giá vốn nguyên liệu), nên báo cáo lãi gộp theo từng ly.
- **Hao hụt:** xuất huỷ nguyên liệu (pha hỏng, đổ bỏ cuối ngày) qua K3 điều chỉnh. Báo cáo **định mức so với thực tế** = lượng theo công thức đã bán so với lượng thực dùng theo kiểm kê.
- Cấu hình "hết nguyên liệu thì chặn bán món hay chỉ cảnh báo" theo chi nhánh.
- **AC:**
  - Bán 10 ly latte (18g/ly): kho hạt cà phê −180g; giá vốn ly hiện trong báo cáo.
  - Sửa công thức sau khi bán: đơn cũ giữ giá vốn đã chốt.

### L4. Quy trình đơn hàng cấu hình được

- **Quy trình (`order_workflow`)** gắn theo **kênh × loại phục vụ**. Mỗi quy trình là danh sách **trạng thái** và **bước chuyển** được phép. Mỗi bước chuyển có:
  - quyền cần có (ví dụ `order:transition:serve`);
  - **hành động hệ thống** gắn kèm, chọn từ danh sách có sẵn: trừ kho, giữ kho, gửi phiếu chế biến, in hoá đơn, cộng điểm, gửi thông báo, tạo vận đơn...;
  - **điều kiện**: đã thanh toán đủ, mọi món đã xong...
- **Mẫu có sẵn (admin sửa được):**

  | Quy trình | Các bước |
  |---|---|
  | Bán lẻ tại quầy (shop sữa) | Tạo → Thanh toán → **Hoàn tất** |
  | Đơn online giao hàng | Chờ xác nhận → Đang chuẩn bị → Đang giao → Đã giao |
  | Cà phê mang đi | Gọi món → Thanh toán → **Đang pha** → **Sẵn sàng (gọi số)** → Đã giao khách |
  | Cà phê trả sau (tại chỗ) | Gọi món → Đang pha → Đã phục vụ → Thanh toán → Hoàn tất |

- **Hành động là các class có sẵn trong code** (`WorkflowAction`), admin chỉ chọn và sắp xếp. Viết thêm hành động mới = 1 class, và nó tự hiện trong danh sách chọn (cùng cơ chế với `PermissionProvider`).
- **Bảo vệ:** không xoá được trạng thái còn đơn đang ở đó; đổi quy trình chỉ áp dụng cho đơn mới (đơn lưu `workflow_version`).
- **AC:**
  - Đổi quy trình cà phê từ "trả trước" sang "trả sau" trên giao diện: đơn mới đi theo luồng mới, không cần deploy.
  - Người không có quyền bước "Huỷ sau khi pha" thì không bấm được bước đó.

### L5. Khu vực chế biến, màn hình bếp/bar, định tuyến in

- **Khu vực chế biến (`prep_station`):** Quầy bar, Bếp, Quầy bánh... thuộc chi nhánh. Mỗi danh mục hoặc sản phẩm được gán vào 1 khu vực.
- Khi đơn tới bước có hành động "gửi phiếu chế biến": tách các dòng theo khu vực, rồi
  - **in phiếu** ở máy in của khu vực, và/hoặc
  - hiện trên **màn hình chế biến (KDS)**: danh sách món chờ theo thời gian, tuỳ chọn tô đậm, bấm "xong" từng món. Xong hết món thì đơn tự chuyển sang "Sẵn sàng" (nếu quy trình có bước đó).
- **Màn hình gọi số cho khách:** hiện các số đã sẵn sàng.
- **Máy in** cấu hình theo chi nhánh: in hoá đơn, in phiếu bar, in tem dán ly (tên món + tuỳ chọn + tên khách).
- Màn hình chế biến không dùng cho shop sữa thì không bật; đây là cấu hình, không phải code riêng.
- **AC:**
  - Đơn gồm 2 cà phê + 1 bánh: phiếu bar có 2 dòng, phiếu bánh có 1 dòng.
  - Bấm xong cả 3 món: đơn sang "Sẵn sàng", số hiện trên màn hình gọi khách.

### L6. Kênh bán và loại phục vụ là dữ liệu

- `sales_channel`: WEB, POS, GRABFOOD, SHOPEEFOOD, SHOPEE, FACEBOOK... Mỗi kênh có:
  - bảng giá (có thể khác giá tại quầy, ví dụ app giao đồ ăn +15%);
  - kho nguồn, quy trình mặc định;
  - connector (nếu kết nối tự động, mức 2: adapter).
- `service_type`: Mang đi, Tại chỗ, Giao hàng, Nhận tại cửa hàng. Mỗi loại quyết định cần thông tin gì (địa chỉ, số bàn, giờ hẹn) và dùng quy trình nào.
- **Bảng giá (`price_list`):** theo kênh, chi nhánh, khung giờ. Bộ máy giá chọn bảng giá trước, rồi mới áp khuyến mãi K4.
- **AC:** cùng món, POS bán 35k còn kênh GrabFood 40k; báo cáo doanh thu tách được theo kênh.

### L7. Thanh toán mở rộng

- **Phương thức thanh toán là dữ liệu:** tiền mặt, chuyển khoản QR, thẻ, ví, voucher giấy, **thẻ trả trước** (nạp tiền, phổ biến ở quán cà phê).
  - Mỗi phương thức có: cho phép thối tiền không, cần mã tham chiếu không, provider (adapter) nào.
- **Tiền tip:** dòng riêng, không tính doanh thu, báo cáo theo nhân viên.
- **Phí dịch vụ / phụ thu:** % hoặc số tiền, theo loại phục vụ, khung giờ (ngày lễ).

---

## 4. Cái gì là module ngành (cần code), cái gì không

| Nghiệp vụ | Cách làm |
|---|---|
| Size, topping, công thức, quy trình pha chế, phiếu bar, gọi số | **Cấu hình** (L1–L5) |
| Giờ vàng, combo sáng, thẻ thành viên, thẻ trả trước | **Cấu hình** (K4, F4, L7) |
| GrabFood, ShopeeFood tự đổ đơn về | **Adapter** `MarketplaceConnector` |
| **Sơ đồ bàn**, gọi món tại bàn, ghép/tách bàn, chuyển bàn, QR gọi món tại bàn | **Module `dine-in`**: dùng L4 (thêm trạng thái), L5, L6 (`service_type` = Tại chỗ) |
| Đặt lịch, phân thợ, thời lượng dịch vụ (spa, salon, phòng khám) | **Module `booking`** |
| Đơn thuốc, thuốc kê đơn (nhà thuốc) | **Module `pharmacy`** |
| Bảo hành theo serial (đồ điện tử) | **Module `warranty`** (dùng `SERIAL` của L1) |

**Extension point** mà lõi cung cấp cho module ngành:

| Extension point | Cho phép |
|---|---|
| `WorkflowAction` | Thêm hành động vào quy trình đơn |
| `OrderFieldProvider` | Thêm trường vào đơn, ví dụ số bàn |
| `ServiceTypeHandler` | Thêm loại phục vụ mới |
| `ProductTypeHandler` | Thêm loại sản phẩm mới, ví dụ thẻ trả trước |
| `PermissionProvider` | Thêm quyền (đã có) |
| `ReportProvider` | Thêm báo cáo |
| `PosPanel` | Thêm panel vào màn hình POS (FE) |

Module ngành **bật/tắt theo chi nhánh** trong cài đặt; tắt thì menu và quyền liên quan ẩn đi.

---

## 5. Mẫu ngành (industry template)

Mở chi nhánh hoặc cửa hàng mới thì **chọn mẫu ngành**. Hệ thống tạo sẵn cấu hình khởi đầu; admin sửa tiếp trên giao diện.

| Mẫu | Tạo sẵn |
|---|---|
| **Bán lẻ mẹ & bé** (hiện tại) | Theo dõi hạn sử dụng; quy trình bán lẻ + online; trục biến thể dung tích; role Thu ngân, Kho |
| **Quán cà phê** | Nhóm tuỳ chọn Size/Đường/Đá/Topping; khu vực Bar; quy trình mang đi gọi số; đơn vị g/ml; role Thu ngân, Pha chế; tem dán ly |
| **Thời trang** | Trục Size × Màu; quy trình bán lẻ; đổi trả 30 ngày |

Mẫu ngành chỉ là **gói dữ liệu cấu hình** (file JSON trong code, hoặc xuất/nhập từ giao diện), không phải code riêng. Thêm mẫu mới không cần lập trình viên: dựng cấu hình trên một chi nhánh mẫu → **xuất mẫu** → dùng lại cho chi nhánh khác.

---

## 6. Cài đặt (settings) theo cấp

- **Bảng `setting`:** key, scope (`SYSTEM` / `BRANCH` / `CHANNEL`), scope_id, value (JSON), kiểu dữ liệu, mô tả.
- Cấp dưới ghi đè cấp trên: chi nhánh ghi đè hệ thống.
- **Mỗi module khai báo setting của mình bằng code** (`SettingProvider`: key, kiểu, mặc định, mô tả, giới hạn), cùng cách với `PermissionProvider`. Giao diện cài đặt tự sinh form từ khai báo này.
- **Ví dụ:**
  - `pos.rounding` (làm tròn tiền)
  - `inventory.allow_negative` (cho bán âm kho)
  - `inventory.block_sale_when_ingredient_out` (hết nguyên liệu thì chặn bán món)
  - `return.days` (số ngày đổi trả)
  - `loyalty.earn_rate` (tỉ lệ tích điểm)
  - `branding.name` / `branding.logo` (tên, logo hiển thị; "MeBe" chỉ còn là một giá trị)
  - `modules.dine_in.enabled` (bật module bàn)
- Đổi cài đặt có audit, và xoá cache (cùng cơ chế với iam).

---

## 7. Ranh giới low-code: giới hạn có chủ đích

Không làm "trình tạo luật tự do" kiểu viết biểu thức hay script trong admin. Lý do: khó test, dễ làm sai tiền và kho, khó tìm lỗi.

- Admin **chọn và kết hợp** các khối có sẵn: loại khuyến mãi, hành động quy trình, nhóm tuỳ chọn, công thức, cài đặt. Mỗi khối được code và test kỹ.
- Cần khối mới: lập trình viên thêm **1 class** theo interface. Khối mới tự hiện trên giao diện cấu hình và không ảnh hưởng khối cũ.
- Mọi cấu hình có **version** + **audit**. Đơn hàng chốt ảnh chụp cấu hình tại thời điểm bán (giá, tuỳ chọn, công thức, khuyến mãi, quy trình), nên sửa cấu hình không làm sai dữ liệu cũ.

---

## 8. Ảnh hưởng tới lộ trình (`docs/plans/POS_PLAN.md` mục 8)

| Giai đoạn | Thay đổi |
|---|---|
| **P0 Nền tảng** (làm trước mọi thứ) | Thêm: **L1 biến thể** (migration product → product + variant, web chạy như cũ), `product_type`, cách theo dõi kho theo biến thể, `setting` + `SettingProvider`, kênh bán là bảng (L6, phần lõi). Đây là thay đổi dữ liệu, phải làm trước khi có kho và đơn POS |
| **P1 Bán tại quầy** | Thêm **L2 tuỳ chọn** (POS cần ngay để giao diện bán đúng từ đầu) |
| **P2** | Thêm **L4 quy trình cấu hình được**: chuyển các trạng thái đơn hiện có thành mẫu quy trình |
| **P3 Kho** | Thêm **L3 công thức + đơn vị đo**, hàng nguyên liệu |
| **P3c Đa ngành** (mới) | **L5** khu vực chế biến + KDS + in theo khu vực + màn hình gọi số; L6 bảng giá theo kênh; L7 tip, phụ thu, thẻ trả trước; **mẫu ngành** + xuất/nhập mẫu. Nghiệm thu: **dựng một quán cà phê hoàn toàn bằng giao diện admin** (menu 20 món có size/topping, công thức, quy trình gọi số, phiếu bar) và bán trọn 1 ca, không sửa dòng code nào |
| **P5 Module ngành** | `dine-in` (sơ đồ bàn) là module đầu tiên, để kiểm chứng các extension point |

---

## 9. Quyết định cần chốt

| # | Câu hỏi | Gợi ý |
|---|---|---|
| 1 | Một doanh nghiệp nhiều ngành/chi nhánh, hay nền tảng cho thuê nhiều doanh nghiệp (SaaS)? | **Một doanh nghiệp**; code không giả định "một cửa hàng" để sau này lên SaaS được |
| 2 | Một chi nhánh có thể chạy 2 ngành cùng lúc (shop sữa có góc cà phê)? | Có: ngành gắn theo **danh mục/khu vực**, không gắn cứng theo chi nhánh |
| 3 | Đổi package `com.n3.mebe` sang tên trung tính? | Có, làm một lần ở P0 khi chưa có thêm module mới |
| 4 | Màn hình chế biến (KDS) chạy trên trình duyệt (tablet) hay app riêng? | Trình duyệt, route `/kds`, cập nhật realtime qua WebSocket/SSE |
| 5 | Cấu hình mẫu ngành lưu ở đâu? | File JSON trong repo (mẫu chuẩn) + xuất/nhập từ giao diện (mẫu tự tạo) |

---

## 10. Tách thành dự án riêng: "kiến trúc mẫu" ai cũng dùng được và tuỳ biến thêm

### 10.1 Ba cách tách

| Cách | Mô tả | Ưu | Nhược |
|---|---|---|---|
| **A. Template để fork** | Một repo mẫu; ai dùng thì copy về rồi sửa thẳng | Dễ làm, dễ hiểu | Mỗi bản fork tự trôi đi: lõi sửa lỗi, vá bảo mật hay thêm tính năng thì các bản fork **không nhận được** |
| **B. Lõi là thư viện + dự án ứng dụng** | Lõi phát hành thành các gói Maven/npm có version (`commerce-core`, `commerce-inventory`, `commerce-pos`, ...). Mỗi cửa hàng là một dự án nhỏ phụ thuộc vào lõi, tuỳ biến qua extension point, cấu hình, module riêng | Nâng cấp lõi chỉ cần tăng version; tuỳ biến không đụng vào lõi | Phải giữ API của lõi ổn định, có tài liệu, có changelog; tốn công hơn |
| **C. Monorepo: lõi + các "bản phân phối"** | Một repo chứa lõi và nhiều ứng dụng (`apps/mebe`, `apps/coffee-demo`) dùng lõi | Sửa lõi và kiểm chứng ngay trên ứng dụng thật trong cùng một commit | Người ngoài muốn dùng vẫn phải lấy cả repo |

**Khuyến nghị: đi theo lộ trình C → B, không làm A.**

1. **Bây giờ (C):** tách ngay trong repo này thành **Maven multi-module**:
   - `platform/*`: lõi, không được biết gì về MeBe.
   - `apps/mebe`: cửa hàng sữa, chỉ chứa cấu hình, mẫu ngành, tuỳ biến riêng.
   - MeBe là "khách hàng đầu tiên" của nền tảng.
2. **Khi đã có ứng dụng thứ hai chạy thật** (ví dụ `apps/coffee-demo` dựng bằng cấu hình ở P3c): khi đó mới chắc lõi đủ tổng quát. **Tách `platform/*` sang repo riêng** và phát hành có version (B).
3. Tách sớm hơn bước 2 là đoán trước nhu cầu mà chưa có người dùng thật. Kết quả thường là các abstraction sai, rồi phải phá vỡ API liên tục.

### 10.2 Cấu trúc đề xuất

```
platform/                      ← lõi (sau này thành repo riêng, phát hành gói)
  platform-shared/             ← security SPI, event, setting, exception, money
  platform-iam/                ← đã có (module iam hiện tại)
  platform-catalog/            ← sản phẩm, biến thể, tuỳ chọn, công thức
  platform-inventory/          ← kho, sổ kho, kiểm kê, chuyển kho
  platform-purchasing/
  platform-pricing/            ← bảng giá + PromotionEngine
  platform-order/              ← đặt hàng lõi + workflow
  platform-payment/            ← PaymentProvider SPI
  platform-pos/
  platform-starter/            ← Spring Boot starter: thêm 1 dependency là có đủ lõi
  platform-admin-ui/           ← FE: khung admin + các màn hình cấu hình (gói npm)
  platform-pos-ui/             ← FE: màn hình bán, KDS (gói npm)
modules/                       ← module ngành, mỗi cái là 1 gói tuỳ chọn
  module-dine-in/   module-booking/   adapter-vnpay/   adapter-ghn/ ...
apps/
  mebe/                        ← cửa hàng sữa: cấu hình + mẫu ngành + code riêng (nếu có)
  coffee-demo/                 ← ví dụ quán cà phê, chỉ cấu hình, không code nghiệp vụ
```

### 10.3 Ba cấp tuỳ biến cho người dùng nền tảng

1. **Không code:** giao diện admin (cấu hình, mẫu ngành, quyền).
2. **Code ít, không đụng lõi:**
   - Viết class theo SPI: `PermissionProvider`, `WorkflowAction`, `PromotionRule`, `PaymentProvider`, `SettingProvider`, `OrderFieldProvider`, ...
   - Thêm bảng riêng qua migration của ứng dụng.
   - Ghi đè giao diện qua theme và slot.
3. **Module riêng:** đóng gói thành module, có thể chia sẻ cho người khác dùng.

**Quy tắc vàng: người dùng nền tảng không bao giờ phải sửa code trong `platform/`.** Nếu phải sửa, nghĩa là lõi đang thiếu một extension point, và cần bổ sung nó vào lõi.

### 10.4 Những thứ bắt buộc khi làm nền tảng (khác hẳn làm 1 cửa hàng)

- **API công khai rõ ràng:** phân biệt gói `api`/`spi` (được dùng, giữ ổn định) với `internal` (được phép đổi). Có test kiến trúc (ArchUnit) chặn `apps/*` gọi vào `internal`.
- **Semantic versioning + changelog.** Phá API thì tăng major, kèm hướng dẫn nâng cấp.
- **Migration DB tách theo module:**
  - Mỗi module có thư mục Flyway riêng và bảng lịch sử riêng (hoặc dải version riêng), để lõi và ứng dụng thêm migration không đụng nhau.
  - Ứng dụng không sửa bảng của lõi; cần thêm dữ liệu thì dùng bảng mở rộng hoặc thuộc tính tuỳ biến (L1).
- **Không có thương hiệu hay dữ liệu MeBe trong lõi:** tên, logo, seed dữ liệu đều nằm ở `apps/mebe`.
- **Tài liệu:** hướng dẫn bắt đầu trong 15 phút, mô tả từng SPI, ví dụ module mẫu, `apps/coffee-demo` làm ví dụ sống.
- **CI cho lõi:** test lõi chạy độc lập, kèm test tích hợp với cả `apps/mebe` lẫn `apps/coffee-demo` để biết thay đổi lõi có làm hỏng ứng dụng không.
- **Giấy phép (license),** nếu mở cho người khác: MIT/Apache (dùng tự do) hay AGPL (sửa lõi phải chia sẻ lại). Đây là quyết định kinh doanh.

### 10.5 Nên tự làm hay dựa trên cái có sẵn?

Thị trường đã có các nền tảng mã nguồn mở cùng hướng: **Odoo** (ERP + POS, Python), **Medusa** (commerce headless, Node), **Saleor** (Python/GraphQL), **Sylius** (PHP). Tự làm lõi riêng hợp lý khi:
- muốn giữ stack Java/Spring + React hiện tại;
- cần nghiệp vụ Việt Nam: VietQR, hoá đơn điện tử, GHN/GHTK, sàn Shopee/TikTok;
- coi đây là sản phẩm hoặc đồ án dài hạn.

Nếu chỉ cần **vận hành cửa hàng nhanh**, dùng nền tảng có sẵn rẻ hơn nhiều.

### 10.6 Bước đầu tiên cụ thể (nhỏ, làm được ngay sau khi chốt)

1. Đổi package `com.n3.mebe` thành `<tên-nền-tảng>.platform.*` cho phần lõi, và `...apps.mebe` cho phần riêng.
2. Chuyển `backend` thành Maven multi-module: `platform-shared`, `platform-iam` và `apps/mebe` trước (iam đã gần như độc lập). Các module khác tách dần theo P0–P3.
3. Thêm ArchUnit test: `platform..` không được phụ thuộc `apps..`.
4. Tạo `apps/coffee-demo` rỗng ngay từ đầu, để mọi tính năng lõi đều phải tự hỏi "quán cà phê có dùng được không?".
