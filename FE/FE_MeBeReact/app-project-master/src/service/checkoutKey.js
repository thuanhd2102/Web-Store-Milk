// Idempotency-Key cho một lần đặt hàng: bấm lại / tải lại trang sau khi mạng chậm vẫn gửi đúng khoá cũ,
// nên server chỉ tạo một đơn. Lưu ở sessionStorage vì trang đặt hàng có thể bị rời đi khi đang chờ.
const PREFIX = "checkoutKey:";

const newKey = () => {
    if (window.crypto.randomUUID) {
        return window.crypto.randomUUID();
    }
    // randomUUID chỉ có trên https/localhost
    return Array.from(window.crypto.getRandomValues(new Uint8Array(16)), (b) => b.toString(16).padStart(2, "0")).join("");
};

export const checkoutKey = {
    /**
     * COD: giữ khoá đến khi biết chắc kết quả, kể cả khi khách sửa đơn (đơn trước có thể đã được ghi nhận, server sẽ báo).
     * VNPay: link chưa trả tiền thì chưa có đơn, nên sửa đơn là lấy khoá mới để có link đúng số tiền.
     */
    get: (method, orderData) => {
        const content = method === "COD" ? "" : JSON.stringify(orderData);
        const saved = JSON.parse(sessionStorage.getItem(PREFIX + method) || "null");
        if (saved && saved.content === content) {
            return saved.key;
        }
        const key = newKey();
        sessionStorage.setItem(PREFIX + method, JSON.stringify({ key, content }));
        return key;
    },
    clear: (method) => sessionStorage.removeItem(PREFIX + method),
};
