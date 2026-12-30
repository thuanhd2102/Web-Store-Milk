package com.n3.mebe.order.dto.response;

/** Người nhận ghi trên đơn. */
public record OrderContactResponse(String firstName, String lastName, String email, String phoneNumber) {
}
