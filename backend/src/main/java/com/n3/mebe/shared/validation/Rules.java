package com.n3.mebe.shared.validation;

/** Quy tắc dùng chung cho nhiều request. Độ dài tối đa khớp với cột trong DB. */
public final class Rules {

    public static final String PHONE = "\\d{10,11}";
    /** Cho phép để trống (tài khoản Google chưa có số điện thoại). */
    public static final String PHONE_OPTIONAL = "(\\d{10,11})?";
    public static final String PHONE_MSG = "Số điện thoại phải có 10-11 chữ số";

    public static final String EMAIL_REQUIRED = "Vui lòng nhập email";
    public static final String EMAIL_MSG = "Email không hợp lệ";

    public static final String FIRST_NAME_MSG = "Vui lòng nhập họ (tối đa 50 ký tự)";
    public static final String LAST_NAME_MSG = "Vui lòng nhập tên (tối đa 50 ký tự)";
    public static final String BIRTH_MSG = "Ngày sinh không được ở tương lai";

    /** BCrypt chỉ dùng 72 byte đầu, dài hơn là vô nghĩa. */
    public static final int PASSWORD_MIN = 6;
    public static final int PASSWORD_MAX = 72;
    /** Khi sửa: bỏ trống = giữ mật khẩu cũ. */
    public static final String PASSWORD_OPTIONAL = "\\s*|.{6,72}";
    public static final String PASSWORD_MSG = "Mật khẩu phải có 6-72 ký tự";

    /** Mức trần cho một số tiền người dùng nhập. Cột trong DB rộng hơn (DECIMAL(19, 2)) để chứa tổng đơn. */
    public static final String MONEY_MAX = "99999999";
    public static final String MONEY_MSG = "Số tiền phải từ 0 đến 99.999.999đ";

    private Rules() {
    }
}
