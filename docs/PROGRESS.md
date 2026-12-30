# Tiến độ học và làm

> **Đích:** lên junior/mid backend. Giải thích được cách Spring hoạt động, xử lý được nhiều người dùng cùng lúc, và nói rõ được vì sao chọn cách này mà không chọn cách kia.
> **Sản phẩm để kể:** một service quản lý kho riêng, phục vụ nhiều app (Me&Be trước, coffee-pos sau).
> **Vấn đề thật để kể:** kho và cửa hàng không đồng bộ, có đoạn phải nhờ người nhập tay nên số bị lệch.
> **Cách làm:** Claude viết code và giải thích kỹ; giải thích kể theo vấn đề (lỗi gì sẽ xảy ra, có mấy cách, vì sao chọn cách này); bạn nói lại bằng lời của mình. Khái niệm ghi ở [CONCEPTS.md](CONCEPTS.md), đầu mỗi buổi hỏi lại vài cái cũ. Không có hạn: lúc nào rảnh thì mở file này, làm tiếp mục đang dở.

## Đang ở đâu

**Mục kế tiếp: 1.1 order-snapshot.** Đã xong 0/21.

Trước đó đã xong phần dọn lõi BE (`docs/CORE_PLAN.md`), kiến thức nằm ở `docs/LEARN_SPRING.md`.

## Lộ trình

Mỗi chặng bắt đầu từ một **vấn đề**, công nghệ chỉ là cách giải. Chặng 1 trùng nhóm 1 trong `docs/ECOMMERCE_PLAN.md`.

### Chặng 1. Hiểu Spring từ bên trong (trong Me&Be, nhánh `refactor/core`)

*Vấn đề: muốn tách kho ra thì trước hết ranh giới trong app phải sạch.*

- [ ] **1.1 order-snapshot**: đơn tự lưu tên và giá hàng. Học: JPA nạp dữ liệu lúc nào, migration trên bảng đang có dữ liệu.
- [ ] **1.2 order-no-entity**: `Order` không trỏ entity của module khác. Học: persistence context, lazy loading, N+1.
- [ ] **1.3 module-api**: module chỉ gọi nhau qua gói `api`. Học: bean, dependency injection, proxy. Có test chạy bản sai trước để thấy `@Transactional` mất tác dụng khi gọi hàm trong cùng class.
- [ ] **1.4 durable-events**: event không mất khi app tắt giữa chừng. Học: các pha của transaction, outbox, chạy lại nhiều lần vẫn đúng.
- [ ] **1.5 ci-fe**: CI cho FE.

### Chặng 2. Service kho chạy độc lập (repo mới)

*Vấn đề: 100 người cùng mua món cuối, chỉ một người được.*

- [ ] **2.1** Khung dự án: Spring Boot, PostgreSQL, Flyway, test với DB thật. Học: auto-configuration, khác nhau giữa SQL Server và PostgreSQL.
- [ ] **2.2** Kho, tồn, sổ kho chỉ thêm dòng. Học: thiết kế dữ liệu, bất biến "tổng sổ kho = tồn".
- [ ] **2.3** Giữ hàng, xác nhận, trả lại, tự hết hạn. Học: khoá lạc quan và bi quan, mức cô lập, deadlock.
- [ ] **2.4** Gọi lại không trùng. Học: idempotency.
- [ ] **2.5** Mỗi app có khoá riêng, chỉ thấy kho được cấp. Học: Spring Security filter chain.
- [ ] **2.6** Test tải và chứng minh không bán quá. Học: đo trước, tối ưu sau; index, connection pool.

### Chặng 3. Nối Me&Be với service kho

*Vấn đề: một transaction nay thành hai DB. Bên kia chết giữa chừng thì sao?*

- [ ] **3.1** Gọi HTTP có timeout, thử lại, ngắt mạch. Học: hệ phân tán hỏng kiểu gì.
- [ ] **3.2** Huỷ đơn, hết hạn trả tiền thì trả hàng qua nhiều service. Học: saga, nhất quán sau cùng.
- [ ] **3.3** Event qua message broker. Học: RabbitMQ hay Kafka, tin lặp, tin sai thứ tự.
- [ ] **3.4** Chuyển dữ liệu tồn từ Me&Be sang mà không dừng bán. Học: chạy song song, so số, quay lui.

### Chặng 4. Vận hành và kể lại

*Vấn đề: đơn bị chậm, làm sao biết chậm ở service nào?*

- [ ] **4.1** Theo dõi request xuyên service, số đo, cảnh báo.
- [ ] **4.2** Docker, Kubernetes chạy ngay trên máy (0 đồng); chạy hai bản cùng lúc, tắt một bản lúc đang bán.
- [ ] **4.3** Lô, hạn dùng, xuất hàng gần hết hạn trước.
- [ ] **4.4 Soạn hàng**: vị trí kệ, gom nhiều đơn một lượt, sắp đường đi, quét mã báo lấy nhầm, nhiều nhân viên không nhận trùng việc. Đo quãng đường trước và sau. Học: hàng đợi việc bằng khoá, mô hình hoá nghiệp vụ, thuật toán.
- [ ] **4.5 AI**: hỏi đáp về kho bằng tiếng Việt, AI chỉ đọc qua API có phân quyền, không tự bịa số.
- [ ] **4.6** README có sơ đồ, kết quả test tải, các quyết định và lý do; video demo ngắn thay cho link chạy thật.

## Quyết định tạm

Chọn theo mục tiêu ở trên, đổi được trước khi vào chặng 2.

| Việc | Chọn | Vì sao |
|---|---|---|
| Bắt đầu từ code nào | Viết mới, xem lại ý đã làm ở Me&Be và `commerce-platform` | Học và kể được nhiều nhất |
| Ai giữ số tồn thật | Service kho | Nhiều app bán chung một kho. Đổi lại: service này chết thì không chốt được đơn |
| Điểm nhấn | Soạn hàng nhanh và đúng, trên nền tồn kho không bao giờ bán quá | Soạn hàng là bài toán bạn thích; tồn kho đúng là phần hay bị hỏi khi phỏng vấn |
| Số repo | Một repo mới cho kho, không tách nhỏ thêm | Một người bảo trì |

Khi service kho giữ tồn, các mục `stock-reservation`, `stock-owner`, `lot-expiry` trong `ECOMMERCE_PLAN.md` làm ở service kho, không làm hai lần.

## Nhật ký

Mỗi mục xong thì thêm một phần theo mẫu này, mới nhất ở trên.

```
### 1.1 order-snapshot (ngày)
- Làm được gì: người dùng thấy khác ở đâu
- Vì sao làm vậy, đã bỏ cách nào
- Đọc code ở: file, theo thứ tự
- Đã kiểm tra: test nào, kết quả
- Khái niệm mới: thêm vào CONCEPTS.md
- Tự kiểm tra: 3 câu hỏi, trả lời được mới tick
```
