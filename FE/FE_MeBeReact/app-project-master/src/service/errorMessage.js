/** Thông báo lỗi để hiện cho người dùng. */
export const errorMessage = (err) =>
    err.response?.data?.msg || (err.response ? "Có lỗi xảy ra, vui lòng thử lại" : "Không kết nối được máy chủ");

/** Lỗi từng ô do BE trả về khi dữ liệu sai: { tênTrường: "thông báo" }. Lỗi khác thì là {}. */
export const fieldErrors = (err) => {
    const { status, data } = err.response || {};
    return status === 400 && data?.data && typeof data.data === "object" ? data.data : {};
};
