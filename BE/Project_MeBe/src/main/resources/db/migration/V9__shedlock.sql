-- ShedLock: mỗi job định kỳ một dòng, instance nào giành được dòng thì chạy.
CREATE TABLE shedlock (
    name       VARCHAR(64)  NOT NULL CONSTRAINT PK_shedlock PRIMARY KEY,
    lock_until DATETIME2    NOT NULL,
    locked_at  DATETIME2    NOT NULL,
    locked_by  NVARCHAR(255) NOT NULL
);
