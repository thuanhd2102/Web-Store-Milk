-- Sổ ghi event giữa các module (Spring Modulith). Event được ghi cùng transaction với dữ liệu, xử lý xong mới đánh dấu,
-- nên app tắt giữa chừng thì event vẫn còn đây để chạy lại.
-- Tên bảng, tên cột do thư viện quy định. Dùng NVARCHAR vì driver gửi tham số dạng Unicode: cột VARCHAR sẽ không dùng được index.
CREATE TABLE EVENT_PUBLICATION
(
    ID                     NVARCHAR(36)  NOT NULL CONSTRAINT PK_event_publication PRIMARY KEY,
    LISTENER_ID            NVARCHAR(512) NOT NULL,
    EVENT_TYPE             NVARCHAR(512) NOT NULL,
    SERIALIZED_EVENT       NVARCHAR(MAX) NOT NULL,
    PUBLICATION_DATE       DATETIME2(6)  NOT NULL,
    COMPLETION_DATE        DATETIME2(6)  NULL,
    STATUS                 NVARCHAR(20)  NULL,
    COMPLETION_ATTEMPTS    INT           NULL,
    LAST_RESUBMISSION_DATE DATETIME2(6)  NULL
);

CREATE INDEX IX_event_publication_status ON EVENT_PUBLICATION (STATUS, PUBLICATION_DATE);
