# Sổ khái niệm

Mỗi khái niệm ghi: là gì, **dễ nhầm với gì**, nằm ở đâu trong code. Che phần trả lời, tự nói lại bằng lời của mình rồi mới mở ra so.
Đọc rộng hơn: [LEARN_SPRING.md](LEARN_SPRING.md).

**Mức nhớ:** 🔴 còn nhầm hoặc chưa biết · 🟡 đúng một phần · 🟢 tự giải thích được ở hai lần hỏi cách nhau ít nhất một tuần

| Khái niệm | Mức | Hỏi lần cuối |
|---|---|---|
| Bean | 🟡 | 2026-12-30 |
| `@Transactional` và rollback | 🟡 | 2026-12-30 |
| Gọi hàm trong cùng class (proxy) | 🔴 | 2026-12-30 |
| Khoá bi quan, khoá lạc quan | 🟡 | 2026-12-30 |
| Index | 🟡 | 2026-12-30 |
| Event | 🔴 | 2026-12-30 |
| MVC, MVP, REST | 🔴 | 2026-12-30 |
| Master data | 🟡 | 2026-12-30 |

## Spring

### Bean
- **Là gì:** object do **Spring** tạo và quản lý. Mặc định mỗi bean chỉ có một object, tạo lúc app khởi động, rồi Spring đưa vào chỗ nào cần.
- **Dễ nhầm:** không phải mọi object Java. `new Order()` là object thường, Spring không biết tới, nên không tự đưa phụ thuộc vào được.
- **Trong code:** `OrderService` có `@Service` nên là bean; `Order` thì không.

### Proxy và `@Transactional`
- **Là gì:** Spring đưa cho nơi gọi một object **bọc ngoài** bean. Lớp bọc mở transaction, gọi hàm thật, rồi commit hoặc rollback.
- **Dễ nhầm 1:** hàm A gọi hàm B trong cùng class là gọi thẳng, **không đi qua lớp bọc**. A không có transaction thì `@Transactional` trên B không có tác dụng. A đã có thì B chạy chung transaction của A.
- **Dễ nhầm 2:** mặc định chỉ rollback với `RuntimeException` và `Error`. Checked exception (như `IOException`) thì vẫn **commit**.
- **Dễ nhầm 3:** transaction không tự chặn hai người mua món cuối. Việc đó cần khoá hoặc câu `UPDATE` có điều kiện.
- **Trong code:** `OrderService.placeOrder` bản 3 tham số gọi bản 4 tham số cùng class. Vẫn đúng vì bản ngoài đã có `@Transactional`.

### Event
- **Là gì:** thông báo "việc này đã xảy ra". Nơi phát không biết ai nghe.
- **Khác gọi hàm:** gọi hàm là ra lệnh, phải biết rõ bên kia. Thêm một việc mới thì event chỉ cần thêm người nghe, không sửa nơi phát.
- **Dễ nhầm:** event **không** tự chạy nền. `@EventListener` chạy ngay, cùng luồng, cùng transaction với nơi phát.
- **Trong code:** `OrderPlacedEvent` phát ở `OrderService`, nghe ở `OrderPlacedMailListener` (ghi mail vào hộp thư đi).

## Database

### Hai người mua món cuối
| Cách | Ý tưởng | Hợp khi |
|---|---|---|
| Khoá bi quan | Khoá dòng trước, người sau đứng chờ | Hay tranh nhau, phải đọc rồi tính nhiều bước |
| Khoá lạc quan (`@Version`) | Không khoá; lúc lưu thấy bản cũ thì báo lỗi, làm lại | Ít khi đụng nhau, như hai admin sửa một đơn |
| `UPDATE` có điều kiện | `... SET quantity = quantity - 1 WHERE quantity >= 1`, sửa được 0 dòng là hết hàng | Trừ một con số |

- **Trong code:** trừ kho dùng cách thứ ba (`IProductRepository.reserveStock`); sửa đơn dùng `@Version`; đổi kho bán online dùng khoá bi quan (`IWarehouseRepository`).

### Index
- **Là gì:** bảng tra đã sắp xếp, giúp tìm dòng mà không phải đọc cả bảng, giống mục lục sách.
- **Vì sao không đánh hết:** tốn chỗ, và quan trọng hơn là **mỗi lần ghi phải cập nhật mọi index**, nên ghi chậm đi.
- **Dễ nhầm:** có index chưa chắc tìm nhanh. `LIKE '%sữa%'` không nhảy thẳng tới chỗ cần được, giống tra từ điển mà không biết chữ cái đầu. Tìm sản phẩm hiện nay đang viết kiểu này.

## Kiến trúc

### MVC, MVP, REST
Ba thứ này trả lời **ba câu hỏi khác nhau**, nên không so hơn thua được.

| Tên | Trả lời câu hỏi | Ý chính |
|---|---|---|
| MVC | Chia code giao diện thế nào? | Controller nhận yêu cầu, Model giữ dữ liệu và nghiệp vụ, View hiển thị |
| MVP (Presenter) | Cũng câu trên, cách khác | View chỉ hiển thị, Presenter quyết định hiện gì. Hay gặp ở app Android đời trước |
| REST API | Hai chương trình nói chuyện thế nào? | Địa chỉ chỉ tài nguyên, GET/POST/PUT/DELETE chỉ hành động |

- **Dễ nhầm:** MVP còn nghĩa khác hẳn là **Minimum Viable Product**, bản nhỏ nhất dùng được. `POS_PLAN.md` dùng nghĩa này.
- **Trong code:** BE dùng Spring **MVC** để viết **REST API**. Controller trả JSON, còn phần hiển thị là React.

### Master, reference, transaction data
| Loại | Là gì | Ví dụ |
|---|---|---|
| Master | Những thứ chính mà việc kinh doanh xoay quanh, ít đổi | Sản phẩm, khách, kho |
| Reference | Danh sách để chọn | Trạng thái đơn, cách thanh toán |
| Transaction | Việc đã xảy ra, thêm mới liên tục | Đơn hàng, sổ kho |

- **Dễ nhầm:** master data không liên quan tới kế thừa. Còn "transaction data" không phải `@Transactional`.
