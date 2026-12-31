package com.n3.mebe.shared.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

public enum ErrorCode {

    PRODUCT_NO_EXIST(1000, "Product does not exist"),
    USER_EXIST(1001, "User existed"),
    PRODUCT_NAME_EXIST(1002, "Product name already exist"),
    NO_USER_EXIST(1003, "No User existed"),
    Address_NO_EXIST(1004, " Address does not exist"),
    INVALIDATE_MESSAGE_KEY(1005, "Invalid message key"),
    CATEGORY_EXIST(1006, "Thể loại đã tồn tại"),
    CATEGORY_NO_EXIST(1007, "Thể loại không tồn tại"),
    PRODUCT_SKU_NO_EXIST(1008, "Product sku does not exist"),
    PRODUCT_ATTRIBUTE_NO_EXIST(1009, "Product attribute does not exist"),
    PRODUCT_ATTRIBUTE_EXIST(1010, "Product attribute exist"),
    ORDER_NO_EXIST(1011, "Đơn hàng không tồn tại"),
    ORDER_NOT_CANCEL(1014, "Order cannot be cancelled"),
    INVENTORY_NO_EXIST(1012, "Inventory does not exist"),
    PRODUCT_QUANTITY_END(1013, "Product quantity out"),
    REVIEW_NOT_FOUND(1015, "Review does not exist"),
    ORDER_DETAILS_NO_EXIST(1016, "Order details does not exist"),
    EMAIL_EXIST(1017, "Email đã tồn tại"),
    USERNAME_EXIST(1018, "Username đã tồn tại"),
    Address_EXIST(1019, " Address đã tồn tại "),
    PHONE_NUMBER_EXIST(1020, " Số điện thoại đã tồn tại"),
    PRODUCT_QUANTITY_NOT_OUT(1021, " Sản phẩm đã hết hàng"),
    SUB_CATEGORY_NO_EXIST(1022, "Id không tồn tại"),
    VOUCHER_NO_EXIST(1023, "Id voucher không tồn tại"),
    VOUCHER_CODE_EXIST(1024, "Code voucher đã tồn tại"),
    VOUCHER_CODE_NO_EXIST(1025, "Code voucher không tồn tại"),
    VOUCHER_USED(1026, "Mã khuyến mãi đã được sử dụng"),
    BAN_ACCOUNT(1027, "Tài khoản đã bị khóa"),
    EMAIL_NO_EXIST(1028, "Email không tồn tại trên hệ thống"),
    SUB_CATEGORY_ID_NO_EXIST(1029, "ID không tồn tại"),
    SUB_CATEGORY_NAME_EXIST(1030, "Name SubCate đã tồn tại"),
    SUB_CATEGORY_SLUG_EXIST(1031, "Slug SubCate đã tồn tại"),
    EMAIL_HAVE_ACCOUNT(1032, "Email đã có tài khoản đăng ký, vui lòng chuyển sang trang nhập hoặc nhập email mới"),
    PASSWORD_TIME_OUT(1033, "Mật khẩu tạm thời đã hết hạn!"),
    INVALID_ORDER_ITEM(1034, "Danh sách sản phẩm đặt hàng không hợp lệ"),
    INVALID_SHIP_ADDRESS(1035, "Vui lòng nhập địa chỉ giao hàng"),
    PRODUCT_NOT_FOR_SALE(1036, "Sản phẩm không còn được bán"),
    VOUCHER_INACTIVE(1037, "Mã khuyến mãi đang bị tắt"),
    VOUCHER_EXPIRED(1038, "Mã khuyến mãi chưa bắt đầu hoặc đã hết hạn"),
    VOUCHER_OUT_OF_USES(1039, "Mã khuyến mãi đã hết lượt sử dụng"),
    VOUCHER_MINIMUM_NOT_REACHED(1040, "Đơn hàng chưa đạt giá trị tối thiểu để dùng mã khuyến mãi"),
    VOUCHER_INVALID(1041, "Mã khuyến mãi không hợp lệ"),
    CONCURRENT_MODIFICATION(1042, "Dữ liệu vừa được người khác cập nhật, vui lòng tải lại và thử lại", HttpStatus.CONFLICT),

    // Phân quyền (iam)
    UNAUTHENTICATED(1043, "Bạn cần đăng nhập để thực hiện thao tác này", HttpStatus.UNAUTHORIZED),
    ACCESS_DENIED(1044, "Bạn không có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN),
    ROLE_NOT_FOUND(1045, "Vai trò không tồn tại", HttpStatus.NOT_FOUND),
    ROLE_CODE_EXIST(1046, "Mã vai trò đã tồn tại", HttpStatus.CONFLICT),
    ROLE_CODE_INVALID(1047, "Mã vai trò chỉ gồm chữ in hoa, số, dấu gạch dưới (2-50 ký tự, bắt đầu bằng chữ)"),
    ROLE_NAME_REQUIRED(1048, "Vui lòng nhập tên vai trò"),
    ROLE_SYSTEM_PROTECTED(1049, "Không thể xoá hoặc đổi mã vai trò hệ thống"),
    ROLE_IN_USE(1050, "Vai trò đang được gán cho người dùng, hãy gỡ trước khi xoá", HttpStatus.CONFLICT),
    PERMISSION_NOT_FOUND(1051, "Quyền không tồn tại hoặc đã ngừng sử dụng"),
    PERMISSION_ESCALATION(1052, "Bạn không thể cấp, gỡ hoặc sửa quyền mà chính bạn không có", HttpStatus.FORBIDDEN),
    LAST_SUPER_ADMIN(1053, "Phải còn ít nhất một tài khoản Quản trị viên cao nhất đang hoạt động", HttpStatus.CONFLICT),

    TARGET_HAS_MORE_ACCESS(1065, "Không thể đổi email hoặc mật khẩu của người có quyền cao hơn bạn", HttpStatus.FORBIDDEN),

    PAYMENT_AMOUNT_MISMATCH(1054, "Giá đơn hàng đã thay đổi so với số tiền đã thanh toán, cửa hàng sẽ liên hệ hoàn tiền", HttpStatus.CONFLICT),


    IDEMPOTENCY_KEY_INVALID(1055, "Idempotency-Key không hợp lệ (8-100 ký tự chữ, số, gạch ngang, gạch dưới)"),
    IDEMPOTENCY_KEY_REUSED(1056, "Đơn hàng trước đó đã được ghi nhận, vui lòng kiểm tra email trước khi đặt lại", HttpStatus.CONFLICT),

    INVALID_GUEST_INFO(1057, "Vui lòng nhập họ tên, email và số điện thoại hợp lệ"),

    OTP_INVALID(1058, "Mã xác minh không đúng hoặc đã hết hạn!"),
    OTP_TOO_MANY_ATTEMPTS(1059, "Bạn đã nhập sai quá nhiều lần, vui lòng gửi lại mã mới", HttpStatus.TOO_MANY_REQUESTS),
    OTP_RESEND_TOO_SOON(1060, "Mã vừa được gửi, vui lòng đợi 1 phút rồi thử lại", HttpStatus.TOO_MANY_REQUESTS),
    EMAIL_NOT_VERIFIED(1061, "Vui lòng xác minh email bằng mã OTP trước", HttpStatus.FORBIDDEN),

    TOO_MANY_REQUESTS(1062, "Bạn thao tác quá nhanh, vui lòng thử lại sau ít phút", HttpStatus.TOO_MANY_REQUESTS),

    LOGIN_FAILED(1063, "Tên đăng nhập hoặc mật khẩu không đúng!", HttpStatus.UNAUTHORIZED),
    OLD_PASSWORD_INCORRECT(1064, "Mật khẩu cũ không khớp"),

    INVALID_REQUEST(1066, "Dữ liệu gửi lên không hợp lệ"),
    PRODUCT_SAVE_FAILED(1067, "Không lưu được sản phẩm, vui lòng thử lại", HttpStatus.INTERNAL_SERVER_ERROR),

    BRANCH_NOT_FOUND(1068, "Cửa hàng không tồn tại", HttpStatus.NOT_FOUND),
    BRANCH_CODE_EXIST(1069, "Mã cửa hàng đã tồn tại", HttpStatus.CONFLICT),
    BRANCH_INACTIVE(1070, "Cửa hàng đã ngừng hoạt động"),
    BRANCH_HAS_WAREHOUSE(1071, "Cửa hàng còn kho đang hoạt động, hãy ngừng các kho đó trước", HttpStatus.CONFLICT),
    WAREHOUSE_NOT_FOUND(1072, "Kho không tồn tại", HttpStatus.NOT_FOUND),
    WAREHOUSE_CODE_EXIST(1073, "Mã kho đã tồn tại", HttpStatus.CONFLICT),
    WAREHOUSE_INACTIVE(1074, "Kho đã ngừng hoạt động"),
    WAREHOUSE_FORBIDDEN(1075, "Bạn không được gán vào cửa hàng của kho này", HttpStatus.FORBIDDEN),
    WAREHOUSE_IS_ONLINE(1076, "Kho này đang cấp hàng cho website, hãy chọn kho online khác trước", HttpStatus.CONFLICT),
    WAREHOUSE_NOT_EMPTY(1077, "Kho còn hàng, hãy chuyển hết sang kho khác trước", HttpStatus.CONFLICT),
    WAREHOUSE_HAS_TRANSFER(1078, "Kho còn phiếu chuyển chưa xong", HttpStatus.CONFLICT),
    STOCK_NOT_ENOUGH(1079, "Kho không đủ hàng để xuất", HttpStatus.CONFLICT),
    STOCK_QUANTITY_INVALID(1080, "Số lượng phải từ 1"),
    STOCK_DUPLICATE_PRODUCT(1081, "Mỗi sản phẩm chỉ được có một dòng trong phiếu"),
    TRANSFER_NOT_FOUND(1082, "Phiếu chuyển kho không tồn tại", HttpStatus.NOT_FOUND),
    TRANSFER_SAME_WAREHOUSE(1083, "Kho đi và kho đến phải khác nhau"),
    TRANSFER_WRONG_STATUS(1084, "Phiếu đã được xử lý, vui lòng tải lại trang", HttpStatus.CONFLICT),
    TRANSFER_RECEIVED_INVALID(1085, "Số thực nhận phải đủ mọi sản phẩm và không vượt số đã xuất"),
    TRANSFER_MISSING_NOTE(1086, "Nhận thiếu hàng thì phải ghi chú lý do"),

    FILE_UPLOAD_FAILED(1087, "Không tải được ảnh lên, vui lòng thử lại", HttpStatus.BAD_GATEWAY),
    ORDER_STATUS_NOT_ALLOWED(1088, "Không thể chuyển đơn sang trạng thái này", HttpStatus.CONFLICT),
    ORDER_NOT_REFUNDABLE(1089, "Chỉ hoàn được đơn đã giao", HttpStatus.CONFLICT),
    ORDER_NOT_EDITABLE(1090, "Đơn đã giao hoặc đã đóng, không sửa được nữa", HttpStatus.CONFLICT),
    SESSION_EXPIRED(1092, "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại", HttpStatus.UNAUTHORIZED),
    PRODUCT_HAS_HISTORY(1093, "Sản phẩm đã có đơn hàng, lịch sử kho hoặc đánh giá nên không xoá được. Hãy chuyển sang \"Không còn bán\"", HttpStatus.CONFLICT),
    CATEGORY_SLUG_EXIST(1094, "Đường dẫn danh mục đã tồn tại"),
    MAIL_SEND_FAILED(1091, "Chưa gửi được mail, vui lòng thử lại sau", HttpStatus.BAD_GATEWAY),

    UNCATEGORIZED_EXCEPTION(9999, "Uncategorized exception"),
    ;


    @Getter
    private int code;


    @Getter
    private String message;

    /** HTTP status trả về khi ném AppException với mã này (mặc định 400). */
    @Getter
    private HttpStatus httpStatus;

    ErrorCode(int code, String message) {
        this(code, message, HttpStatus.BAD_REQUEST);
    }

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

}
