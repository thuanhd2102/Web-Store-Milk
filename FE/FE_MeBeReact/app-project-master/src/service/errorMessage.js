/** Thông báo lỗi để hiện cho người dùng. */
export const errorMessage = (err) =>
    err.response?.data?.msg || (err.response ? "Có lỗi xảy ra, vui lòng thử lại" : "Không kết nối được máy chủ");
