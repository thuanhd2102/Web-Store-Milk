package com.n3.mebe.notification.entity;

public enum OutboxStatus {
    PENDING,
    SENT,
    /** Đã thử hết số lần. Muốn gửi lại: đổi về PENDING và attempts = 0. */
    FAILED
}
