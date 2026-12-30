package com.n3.mebe.order.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.n3.mebe.shared.enums.LabeledEnum;
import com.n3.mebe.shared.enums.LabeledEnumConverter;

import java.util.Set;

/**
 * Trạng thái đơn hàng
 */
public enum OrderStatus implements LabeledEnum {
    PENDING_CONFIRMATION("Chờ xác nhận"),
    PROCESSING("Đang được xử lý"),
    AWAITING_PAYMENT("Đang thanh toán"),
    SHIPPING("Đang giao"),
    DELIVERED("Đã giao"),
    CANCELLED("Đã hủy"),
    REFUNDED("Hoàn trả");

    private static final Set<OrderStatus> OPEN = Set.of(PENDING_CONFIRMATION, PROCESSING, AWAITING_PAYMENT, SHIPPING);

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    /** Đơn chưa kết thúc: còn sửa, giao hoặc huỷ được. */
    public boolean isOpen() {
        return OPEN.contains(this);
    }

    /**
     * Người quản lý được đổi qua lại giữa các bước chưa kết thúc (kể cả lùi lại khi bấm nhầm), giao xong hoặc huỷ.
     * Đơn đã giao, đã huỷ, đã hoàn thì đứng yên: hàng và tiền của nó đã được ghi sổ. Hoàn đơn đi bằng API riêng.
     */
    public boolean canChangeTo(OrderStatus next) {
        return isOpen() && next != REFUNDED;
    }

    @Override
    @JsonValue
    public String getLabel() {
        return label;
    }

    @JsonCreator
    public static OrderStatus fromLabel(String label) {
        return LabeledEnum.fromLabel(OrderStatus.class, label);
    }

    public static class JpaConverter extends LabeledEnumConverter<OrderStatus> {
        public JpaConverter() {
            super(OrderStatus.class);
        }
    }
}
