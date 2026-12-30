import axios from "axios";
import { localService } from "../utils/localService";

export const BASE_URL = process.env.REACT_APP_API_URL || "http://localhost:8080";

export const https = axios.create({ baseURL: BASE_URL });

// Gắn token mới nhất vào từng request; khách chưa đăng nhập thì không gửi header
https.interceptors.request.use((config) => {
    const token = localService.getToken();
    if (token) {
        config.headers.Authorization = "Bearer " + token;
    }
    return config;
});

const isEnvelope = (body) =>
    body !== null && typeof body === "object" && "status" in body && "data" in body && "pageSize" in body;

/** Các API phiên đăng nhập cần gửi và nhận cookie refresh token (HttpOnly). */
export const WITH_COOKIE = { withCredentials: true };
const REFRESH_URL = "/api/v1/auth/refresh";

let refreshing = null;

/** Đổi phiên lấy token mới. Nhiều request cùng hết hạn thì chỉ gọi BE một lần. */
const refreshToken = () => {
    if (!refreshing) {
        refreshing = https.post(REFRESH_URL, null, WITH_COOKIE)
            .then((res) => localService.set(res.data.token))
            .finally(() => { refreshing = null; });
    }
    return refreshing;
};

/**
 * BE bọc mọi kết quả trong { status, message, data, pageSize, currentPage }.
 * Bóc ra ở đây để các trang đọc thẳng res.data; thông báo lỗi nằm ở error.response.data.msg.
 */
https.interceptors.response.use(
    (response) => {
        if (isEnvelope(response.data)) {
            response.message = response.data.message;
            response.data = response.data.data;
        }
        return response;
    },
    async (error) => {
        const { response, config } = error;
        if (response && isEnvelope(response.data)) {
            response.data = { ...response.data, msg: response.data.data?.message || response.data.message };
        }
        const sent = config?.headers?.Authorization;
        if (response?.status !== 401 || !sent || config.url === REFRESH_URL || config.withCredentials) {
            return Promise.reject(error);
        }
        // Token hết hạn: lấy token mới rồi gửi lại đúng request đó, mỗi request chỉ thử một lần
        if (!config.retried) {
            try {
                // Tab khác có thể vừa đổi token xong
                if (sent === "Bearer " + localService.getToken()) await refreshToken();
                return await https({ ...config, retried: true });
            } catch (retryError) {
                // Lỗi mạng hoặc lỗi của chính request gửi lại thì không đăng xuất
                if (retryError.response?.status !== 401) return Promise.reject(retryError);
            }
        }
        localService.remove();
        window.location.href = "/signin";
        return Promise.reject(error);
    }
);
