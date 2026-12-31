package com.n3.mebe.notification.api;

import java.util.Map;

/**
 * Một mail cần gửi. Nội dung do module sở hữu dữ liệu soạn, module notification không biết đơn hàng hay khách là gì.
 *
 * @param template tên file trong resources/templates (không có .html)
 * @param props    biến dùng trong template
 */
public record MailMessage(String to, String subject, String template, Map<String, Object> props) {
}
