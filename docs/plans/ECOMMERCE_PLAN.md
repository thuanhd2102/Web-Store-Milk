# Plan: Me&Be thành trang e-commerce bán được thật

> **Mục tiêu:** khách tìm hàng, đặt, trả tiền, nhận hàng và đổi trả trọn vẹn trên web; shop vận hành được hằng ngày.
> **Kiến trúc:** một ứng dụng chia module rõ ràng (modular monolith), chuẩn bị sẵn để sau này tách microservice (mục 5).
> **Cách làm:** mỗi nhóm nghiệp vụ một nhánh, xong nhóm thì merge vào `dev` rồi mới tách nhánh cho nhóm kế tiếp (mục 4).
>
> Đọc cùng: `docs/plans/POS_PLAN.md` (quầy, kho, đặc tả khuyến mãi K4), `docs/plans/PLATFORM_PLAN.md` (biến thể L1), `docs/plans/CORE_PLAN.md` (đã xong).

## 1. Đang có gì, thiếu gì

Rà code ngày 2026-12-30.

| Khâu | Đã có | Còn thiếu |
|---|---|---|
| Tìm hàng | Danh mục, tìm theo tên | Trang danh mục và tìm kiếm tải hết sản phẩm rồi lọc trên trình duyệt; tìm phải đúng dấu; không có thương hiệu, độ tuổi |
| Trang sản phẩm | Một ảnh, mô tả, giá sale | Không có size/dung tích; **có API đánh giá nhưng web không hiện** |
| Giỏ hàng | Lưu trên trình duyệt | Đổi máy là mất; giá và tồn trong giỏ có thể đã cũ |
| Đặt hàng | COD, VNPay, chống đặt trùng, trừ kho đúng, khách vãng lai mua được | **Voucher có ở BE nhưng web luôn gửi `voucherId: null`**; địa chỉ là một ô chữ |
| Giá trị đơn | Server tự tính tiền | **Không có phí ship**; đơn không lưu tên hàng lúc mua, nên admin đổi tên thì đơn cũ đổi theo |
| VNPay | Kiểm chữ ký, gọi lại nhiều lần chỉ ra một đơn | Trả tiền xong mới tạo đơn: hết hàng lúc đó thì khách mất tiền trước, và **việc cần hoàn tiền chỉ nằm trong log** |
| Giao hàng | Đổi trạng thái bằng tay | Không có vận đơn, mã theo dõi, đối soát COD |
| Sau bán | Huỷ đơn, hoàn cả đơn | Không trả một phần, khách không tự yêu cầu được, khách vãng lai không có trang xem đơn |
| Pháp lý | Địa chỉ và số điện thoại ở chân trang | Chưa có trang chính sách nào (mục 3) |
| SEO | — | Trang trắng khi chưa chạy JS, mô tả vẫn là của Create React App, không có sitemap |
| Vận hành | CI cho BE, health check, mail tự thử lại | Không có HTTPS trong cấu hình deploy, chưa có backup DB, FE chưa có CI |

## 2. Quyết định cần chốt

Không trả lời thì mình làm theo cột gợi ý.

| # | Câu hỏi | Gợi ý |
|---|---|---|
| 1 | Bán thật hay làm đồ án/học? | Làm theo chuẩn bán thật; phần giấy tờ (nhóm 6, 7) chỉ cần khi mở bán thật |
| 2 | Làm tiếp trên Me&Be hay chuyển sang `commerce-platform`? | **Làm tiếp trên Me&Be.** Giữ được dữ liệu, code đang chạy và mục tiêu học Spring. Lấy lại thuật toán đã test của `commerce-platform` (GHN, GHTK, khuyến mãi, cổng thanh toán), không chép nguyên module vì bên đó dùng biến thể và cách truy cập DB khác |
| 3 | Shop tự bán hay cho người khác mở gian hàng? | Tự bán. Mở sàn là thủ tục khác, nặng hơn nhiều |
| 4 | Hãng giao hàng đầu tiên? | GHN, có sẵn interface để thêm GHTK |
| 5 | Giao diện cho khách | Tách phần cửa hàng sang Next.js ở nhóm 10 để Google đọc được; trang admin giữ React hiện tại |
| 6 | Thêm cách trả tiền nào? | Chuyển khoản VietQR có xác nhận tự động (payOS hoặc SePay), sau VNPay |

## 3. Quy định ảnh hưởng tới code

Đây là phần mình đọc được để thiết kế hệ thống, không thay cho tư vấn pháp lý.

**Website tự bán hàng, có đặt hàng online** (Luật TMĐT 122/2025/QH15 và Nghị định 248/2026/NĐ-CP, hiệu lực 01/07/2026):

- Phải được **xác nhận thông báo trước khi vận hành**; UBND cấp tỉnh xác nhận (NĐ 248, Điều 23–24).
- Trang chủ phải có, hoặc dẫn link tới: thông tin chủ website, bảo mật, quyền và nghĩa vụ các bên, cách nhận khiếu nại, giá, thanh toán, giao hàng, đổi trả, điều kiện hạn chế và tiêu chí ưu tiên hiển thị nếu có (NĐ 248, Điều 4–14 và 17).
- Trước khi đặt, khách phải thấy và đồng ý: hàng, số lượng, cách và thời gian giao, khuyến mãi, **tiền hàng / thuế / phí ship tách riêng**, cách trả tiền; được xem lại và sửa. Đặt xong xem lại được (Luật, Điều 12).
- Lưu dữ liệu hợp đồng ít nhất 3 năm, doanh nghiệp nhỏ và hộ kinh doanh ít nhất 1 năm (Luật, Điều 16).

**Sữa cho trẻ dưới 24 tháng** (Nghị định 100/2014/NĐ-CP): được bán, nhưng cấm quảng cáo, và cấm khuyến mại như giảm giá, phiếu giảm giá, tặng quà, tích điểm (Điều 6, 11). Bình bú và núm vú giả cũng bị cấm quảng cáo.

➡ Hệ thống phải **chặn được từng sản phẩm** khỏi giá sale, voucher, điểm và banner. Làm việc này **trước** khi bật voucher trên web. Sản phẩm nào thuộc diện này do shop xác định theo nhãn.

**Dữ liệu cá nhân** (Luật 91/2025/QH15, hiệu lực 01/01/2026): khách có quyền xem, sửa, xoá, rút lại đồng ý.

**Cần kiểm tra lại trước khi mở bán:**
- Nội dung Luật TMĐT đọc qua bản đăng lại; Nghị định 248 đọc từ Công báo.
- Chưa xác nhận Nghị định 100/2014 đã bị sửa đổi hay chưa.
- Chưa tra quy định riêng về bán thực phẩm bổ sung, và về hoá đơn điện tử.

## 4. Checklist theo nhóm nghiệp vụ

Mỗi nhóm nghiệp vụ một nhánh, làm lần lượt. **Xong nhóm 1 đến 7 là mở bán được.** Nhóm 8 trở đi là bán tốt hơn.

| # | Nhánh | Nghiệp vụ | Module chính | Cần xong trước |
|---|---|---|---|---|
| 1 | `refactor/core` | Nền tảng | `order`, dùng chung | — |
| 2 | `feature/checkout` | Giỏ hàng và đặt hàng | `order`, `voucher`, `user` | 1 |
| 3 | `feature/payment` | Thanh toán | `payment`, `inventory` | 2 |
| 4 | `feature/shipping` | Giao hàng | `shipping` (mới) | 2 |
| 5 | `feature/after-sales` | Đổi trả và khiếu nại | `returns`, `support` (mới) | 3, 4 |
| 6 | `feature/compliance` | Chính sách và dữ liệu cá nhân | `content` (mới), `user` | 1 |
| 7 | `ops/production` | Vận hành | deploy, CI | 1–6 |
| 8 | `feature/catalog` | Hàng hoá và tìm kiếm | `catalog`, `wishlist` | 1 |
| 9 | `feature/inventory` | Kho: lô và hạn dùng | `inventory` | 8 |
| 10 | `feature/storefront` | Giao diện cửa hàng | FE (Next.js) | 8 |
| 11 | `feature/promotion` | Khuyến mãi và điểm | `promotion`, `loyalty` (mới) | 8 |
| 12 | `feature/growth` | Chăm khách và báo cáo | `report` (mới), `auth` | 8 |

**Cách làm với nhánh:**

1. Tách nhánh của nhóm từ `dev` mới nhất. Chỉ tách khi bắt đầu làm nhóm đó.
2. Mỗi mục trong checklist là một commit trở lên. Đang làm mà `dev` có thay đổi thì merge `dev` vào nhánh.
3. Cả nhóm xong, test xanh, đúng dòng "Xong khi" thì merge vào `dev`, push, xoá nhánh, rồi mới tách nhánh cho nhóm kế tiếp.
4. Lỗi gấp thì tách `fix/...` riêng từ `dev`, không sửa ké trong nhánh nghiệp vụ.

### 1. Nền tảng (`refactor/core`)

- [x] **order-snapshot**: đơn tự lưu tên hàng, ảnh, giá, mã voucher, tạm tính, giảm giá, phí ship. Admin sửa sản phẩm thì đơn cũ không đổi. Điền dữ liệu cho đơn cũ bằng migration.
- [x] **db-rules**: database tự chặn dữ liệu sai (trùng, trống, số âm), tiền chứa được đơn trên 100 triệu, xoá sản phẩm không mất sổ kho, thêm index còn thiếu. Danh sách ở [DATABASE.md](../guides/DATABASE.md) mục 2.
- [x] **order-no-entity**: `Order` và `OrderDetail` chỉ giữ id của khách, voucher, sản phẩm; không trỏ entity module khác.
- [x] **module-api**: mỗi module có một gói `api` công khai, module khác chỉ gọi vào đó (mục 5).
- [x] **durable-events**: event giữa các module ghi vào DB cùng transaction, lỗi thì tự chạy lại.
- [ ] **ci-fe**: CI build và test FE cho mỗi lần push.

*Xong khi:* đổi tên sản phẩm mà đơn cũ giữ nguyên; tắt app giữa lúc xử lý event, bật lại vẫn chạy tiếp; test cũ vẫn xanh.

### 2. Giỏ hàng và đặt hàng (`feature/checkout`)

- [ ] **promotion-guard**: cờ "không khuyến mại" và "không quảng cáo" trên sản phẩm; server chặn giá sale, voucher. Admin có danh sách sản phẩm đang vi phạm để sửa.
- [ ] **checkout-quote**: API báo giá trả về tạm tính, giảm giá, phí ship, tổng tiền và lỗi từng dòng (hết hàng, đổi giá). Giỏ và trang đặt hàng hiện số của server, không tự cộng.
- [ ] **server-cart**: giỏ của tài khoản lưu ở server, gộp giỏ trên trình duyệt khi đăng nhập.
- [ ] **web-voucher**: nhập mã ở trang đặt hàng, xem mã đang dùng được, trang admin quản lý voucher.
- [ ] **address-book**: địa chỉ có tỉnh/thành, phường/xã (mô hình 2 cấp), số nhà, người nhận, điện thoại. Địa chỉ cũ giữ dạng chữ, khách chọn lại khi đặt.
- [ ] **order-review-step**: bước xem lại trước khi bấm đặt, đủ các mục ở mục 3; trang đặt thành công có mã đơn.
- [ ] **guest-order-lookup**: khách vãng lai xem đơn bằng link riêng trong mail; mã khó đoán, có giới hạn số lần thử.

*Xong khi:* đổi giá lúc khách đang ở trang đặt hàng thì khách được báo trước khi đặt; đơn chỉ có sữa dưới 24 tháng thì không dùng được voucher; đơn lẫn hàng thì voucher chỉ tính trên phần được phép.

### 3. Thanh toán (`feature/payment`)

- [ ] **stock-reservation**: tạo đơn "Đang thanh toán" và **giữ hàng trước** khi sang VNPay; quá hạn thì tự huỷ và trả hàng.
- [ ] **payment-provider**: interface chung cho cổng thanh toán; VNPay là bản cài đặt đầu tiên.
- [ ] **refund-queue**: danh sách "cần hoàn tiền" trong admin thay cho dòng log, có người xử lý và mã giao dịch.
- [ ] **payment-reconcile**: job hỏi lại cổng các giao dịch treo; báo cáo lệch giữa cổng và đơn.
- [ ] **pay-again**: khách trả tiền lại cho đơn chưa trả, hoặc đổi sang COD.
- [ ] **vietqr**: chuyển khoản VietQR, tự xác nhận.
- [ ] Thử VNPay sandbox thật: thành công, huỷ, đóng trình duyệt, báo muộn, báo hai lần.

*Xong khi:* hai người tranh món cuối thì người thứ hai bị báo hết hàng **trước** khi trả tiền; tiền về muộn sau khi đơn huỷ thì tự vào danh sách cần hoàn.

### 4. Giao hàng (`feature/shipping`)

- [ ] **shipping-fee**: module `shipping`; bảng phí theo tỉnh và ngưỡng miễn phí, cân nặng trên sản phẩm.
- [ ] **ghn**: lấy phí, tạo vận đơn, in nhãn, huỷ. Mã đơn của mình gửi kèm để bấm hai lần không ra hai vận đơn. GHN lỗi thì dùng bảng phí nội bộ.
- [ ] **ghn-webhook**: nhận trạng thái từ GHN. GHN không ký webhook, nên kiểm tra header bí mật và chống tin lặp, tin đến sai thứ tự.
- [ ] **tracking-page**: khách xem hành trình đơn; mail khi hàng đi và khi giao xong.
- [ ] **cod-reconcile**: đối soát tiền COD hãng trả với từng đơn. Hiện nay giao xong là ghi "đã thanh toán" dù tiền chưa về.
- [ ] **delivery-failed**: giao không được, hàng hoàn về, nhập lại kho.

*Xong khi:* một đơn COD chạy trọn đặt → vận đơn → giao xong → đối soát trên môi trường thử của GHN.

### 5. Đổi trả và khiếu nại (`feature/after-sales`)

- [ ] **returns**: khách gửi yêu cầu đổi trả kèm ảnh, shop duyệt, trả từng phần, hoàn đúng số đã trả, nhập kho hoặc xuất huỷ.
- [ ] **contact**: form khiếu nại có mã, trạng thái, hạn trả lời.

*Xong khi:* trả 1 trong 3 món của đơn có voucher thì hoàn đúng số tiền đã trả cho món đó, và kho tăng đúng 1.

### 6. Chính sách và dữ liệu cá nhân (`feature/compliance`)

- [ ] **content-pages**: trang nội dung admin tự sửa; chân trang có đủ các mục ở mục 3, thay dòng "nhóm 3 thuộc lớp JS1802".
- [ ] **privacy**: ghi nhận đồng ý, tải dữ liệu của mình, xoá tài khoản (đơn hàng giữ lại theo thời hạn luật, bỏ phần không cần).

*Xong khi:* mọi mục bắt buộc ở mục 3 mở được từ trang chủ; xoá tài khoản xong không còn tìm ra thông tin khách, đơn cũ vẫn đối soát được.

### 7. Vận hành (`ops/production`)

- [ ] **production**: HTTPS, `COOKIE_SECURE=true`, DB và Redis không mở ra ngoài, cố định phiên bản image, cấu hình theo môi trường.
- [ ] **backup**: backup DB hằng ngày, cất ở nơi khác, **đã thử khôi phục**.
- [ ] **alerts**: báo khi app chết, lỗi 5xx tăng, mail hoặc event kẹt, có khoản cần hoàn tiền.
- [ ] **e2e**: test trình duyệt tự động cho luồng mua COD, VNPay giả lập, huỷ, trả hàng.
- [ ] **two-instances**: chạy hai bản app cùng DB và Redis, chạy lại luồng mua hàng.
- [ ] Chủ shop: đổi các mật khẩu, key từng lộ; thay ảnh sản phẩm (dữ liệu mẫu đang dùng ảnh trên máy chủ của trang khác) bằng ảnh được phép dùng; làm thủ tục thông báo website; thử Gmail, Cloudinary, VNPay, GHN bằng tài khoản thật.

*Xong khi:* mua thử một đơn thật bằng tiền thật, hoàn lại được, và khôi phục DB từ backup thành công.

---

**Từ đây là sau khi mở bán.**

### 8. Hàng hoá và tìm kiếm (`feature/catalog`)

- [ ] **variants**: sản phẩm có biến thể (400g/900g, size bỉm), mỗi biến thể có giá, tồn, mã SKU, cân nặng. Hàng cũ thành một biến thể mặc định. Làm **trước** lô, khuyến mãi và POS, vì các phần đó đều gắn vào biến thể.
- [ ] **catalog-attributes**: thương hiệu, xuất xứ, độ tuổi, nhiều ảnh, thông tin nhãn bắt buộc.
- [ ] **search**: lọc, sắp xếp, phân trang ở server; tìm không dấu; gợi ý khi gõ. Dùng SQL Server trước, chỉ thêm máy tìm kiếm riêng khi đo thấy chậm.
- [ ] **reviews-web**: hiện đánh giá, chỉ người đã nhận hàng được viết, shop trả lời và ẩn được.
- [ ] **catalog-no-entity**: `Review`, `WishList` chỉ giữ id của khách và sản phẩm.
- [ ] **cache**: cache danh mục và trang sản phẩm bằng Redis, xoá đúng lúc khi admin sửa.

*Xong khi:* gõ "sua bot" ra "Sữa bột"; tổng tồn trước và sau khi chuyển sang biến thể bằng nhau.

### 9. Kho: lô và hạn dùng (`feature/inventory`)

- [ ] **stock-owner**: `inventory` là nơi duy nhất ghi tồn; `catalog` chỉ nhận số để hiển thị.
- [ ] **inventory-no-entity**: `StockTransferLine`, `Warehouse` chỉ giữ id của sản phẩm và cửa hàng.
- [ ] **lot-expiry**: lô và hạn dùng; bán lô gần hết hạn trước, chặn hàng hết hạn (POS_PLAN K3).

*Xong khi:* bán tự trừ lô gần hết hạn trước, lô hết hạn không bán được; danh sách ngoại lệ trong `ArchitectureTest` trống.

### 10. Giao diện cửa hàng (`feature/storefront`)

- [ ] **storefront-next**: cửa hàng bằng Next.js, đường dẫn có tên sản phẩm, chuyển hướng link cũ, sitemap, dữ liệu sản phẩm cho Google.

*Xong khi:* tắt JS vẫn đọc được trang sản phẩm; link cũ vẫn dẫn đúng chỗ.

### 11. Khuyến mãi và điểm (`feature/promotion`)

- [ ] **promotions**: khuyến mãi tự động theo K4 (giảm sản phẩm, bậc số lượng, mua X tặng Y, miễn phí ship); voucher cũ chuyển sang bộ máy này.
- [ ] **loyalty**: điểm thành viên, trừ lại khi trả hàng, không tính cho sản phẩm bị cấm khuyến mại.

*Xong khi:* cùng một giỏ, trang đặt hàng và đơn ra cùng số tiền; trả hàng thì trừ lại đúng số điểm.

### 12. Chăm khách và báo cáo (`feature/growth`)

- [ ] **reorder**: mua lại một chạm, nhắc mua lại bỉm và sữa thường (phải có đồng ý nhận tin).
- [ ] **reports**: doanh thu, tỉ lệ bỏ giỏ, tỉ lệ huỷ và hoàn, hàng bán chạy, hàng sắp hết.
- [ ] **social-login**: đăng nhập Google.
- [ ] **e-invoice**: hoá đơn điện tử, sau khi hỏi kế toán.

*Xong khi:* doanh thu trong báo cáo khớp tổng các đơn và tiền cổng thanh toán trả về.

## 5. Chuẩn bị cho microservice

**Không tách bây giờ.** Một người làm mà tách sớm thì phải gánh thêm mạng, đồng bộ dữ liệu và nhiều lần deploy, trong khi chưa có tải. Việc cần làm là giữ ranh giới sạch để lúc cần thì tách từng module, không viết lại.

### Đang vướng gì

| Vướng | Ở đâu | Cách gỡ |
|---|---|---|
| Entity trỏ sang module khác | `Review`, `WishList` → `User`, `Product`; `StockTransferLine` → `Product`; `Warehouse` → `Branch` | Chỉ giữ id và ảnh chụp dữ liệu cần dùng (nhóm 8, 9) |
| Module này dùng repository của module kia | `inventory → catalog`, `inventory → branch` (danh sách `NOT_YET_THROUGH_API` trong `ArchitectureTest`) | `product.quantity` về hẳn `inventory`; còn lại gọi qua `api`. Xoá hết ngoại lệ (nhóm 9) |
| Câu JPQL đọc bảng của module khác, ArchUnit không thấy được | `IStaffBranchRepository`, `IIamUserRoleRepository`, `IStockLevelRepository`, `IStockMovementRepository` | Khi tách: hỏi qua `api`, hoặc giữ bản sao dữ liệu cần đọc |
| `@EventListener` còn chạy cùng transaction với module phát | `StockService`, `WarehouseService`, `SessionRevokeListener`, `UserAccessEventListener` | Khi tách: đổi sang event bền, chấp nhận trễ một lúc |
| Khoá ngoại nối bảng của các module | Phần lớn bảng | Bảng mới không tạo khoá ngoại sang module khác; bảng cũ gỡ khi tách |
| Đặt hàng là một transaction chạm `order`, `inventory`, `voucher`, `payment` | `OrderService.placeOrder` | **Giữ nguyên.** Đây là lợi thế lớn nhất của monolith; bốn phần này tách sau cùng |

### Quy tắc từ nay

1. Module khác chỉ gọi gói `api` (interface và DTO), không nhận entity. ArchUnit chặn.
2. Mỗi bảng có đúng một module được ghi. Module mới dùng schema SQL Server riêng, ví dụ `shipping.shipment`.
3. Event có mã riêng, phiên bản, và dữ liệu đủ dùng; bên nhận chạy lại nhiều lần vẫn đúng.
4. Gọi dịch vụ ngoài luôn có timeout, và không nằm trong transaction DB.
5. Không giữ trạng thái trong bộ nhớ app: chạy hai bản cùng lúc vẫn đúng.

Event bền dùng **Spring Modulith 2.2** (hợp với Spring Boot 4.2): nó có sẵn sổ ghi event trong DB, và sau này đẩy được ra Kafka/RabbitMQ. Nâng Spring Boot thì nâng cùng.

### Khi nào tách, tách gì trước

Chỉ tách khi có ít nhất một lý do **đo được**: phần đó cần nhiều máy hơn hẳn phần còn lại, lỗi của nó kéo sập cả web, hoặc có đội riêng cần deploy riêng.

| Thứ tự | Module | Vì sao |
|---|---|---|
| 1 | `notification` | Đã chạy nền qua hộp thư đi, chậm vài phút không sao |
| 2 | `shipping` | Phụ thuộc hãng ngoài, giao tiếp chủ yếu bằng event |
| 3 | Tìm kiếm và đọc `catalog` | Lượt đọc nhiều nhất, dùng bản sao dữ liệu được |
| 4 | `auth`, `user`, `iam` | Chỉ khi có app thứ hai dùng chung tài khoản |
| Cuối | `order`, `inventory`, khuyến mãi, `payment` | Đang chung transaction. Tách thì phải thay bằng chuỗi bước có hoàn tác (saga) |

Mỗi lần tách: đưa module ra app riêng → đổi bản cài đặt của `api` từ gọi trực tiếp sang HTTP hoặc event → chuyển bảng sang DB riêng → chạy song song, so kết quả → bỏ bản cũ. Lúc đó mới thêm message broker, API gateway và theo dõi request xuyên dịch vụ.

## 6. Thứ tự làm

`1 Nền tảng → 2 Đặt hàng → 3 Thanh toán → 4 Giao hàng → 5 Đổi trả → 6 Chính sách → 7 Vận hành → (mở bán) → 8 … 12`

- Muốn bán hàng nhiều size ngay từ đầu thì kéo nhóm 8 lên trước nhóm 2: càng để sau, càng nhiều bảng phải chuyển sang biến thể.
- **Việc đầu tiên: order-snapshot trong `refactor/core`.** Nhỏ, sửa một lỗi có thật, và gỡ luôn phần nối `order` với `catalog`.

## 7. Mỗi nhánh được merge khi

- [ ] Có test cho đường đúng, đường lỗi và trường hợp hai người làm cùng lúc nếu đụng tiền hoặc kho.
- [ ] Đổi DB bằng migration mới, đã chạy thử trên bản sao DB hiện tại.
- [ ] Endpoint mới có quyền rõ ràng; không lộ dữ liệu của khách khác.
- [ ] Đã bấm thử trên trình duyệt, cả màn hình điện thoại.
- [ ] CI xanh, checklist này được tick.

## 8. Nguồn

- [Nghị định 248/2026/NĐ-CP, Công báo số 407](https://congbaocdn.chinhphu.vn/180507251028987904/2026/7/18/469983-1784195076_v1_1784336573_signed.pdf)
- [Luật Thương mại điện tử 122/2025/QH15 (bản đăng lại)](https://hethongphapluat.com/luat-thuong-mai-dien-tu-2025/khoan-1-dieu-11)
- [Nghị định 100/2014/NĐ-CP (bản đăng lại)](https://caselaw.vn/van-ban-phap-luat/116963-nghi-dinh-so-100-2014-nd-cp-ngay-06-11-2014-cua-chinh-phu-quy-dinh-ve-kinh-doanh-va-su-dung-san-pham-dinh-duong-dung-cho-tre-nho-binh-bu-va-vu-ngam-nhan-tao)
- [Luật Bảo vệ dữ liệu cá nhân 91/2025/QH15](https://vneconomy.vn/nhung-diem-moi-trong-luat-bao-ve-du-lieu-ca-nhan-tu-112026.htm)
- [GHN: API](https://developer.ghn.vn/en/docs/getting-started/overview), [GHN: webhook](https://developer.ghn.vn/en/docs/webhook/callback-order-status)
