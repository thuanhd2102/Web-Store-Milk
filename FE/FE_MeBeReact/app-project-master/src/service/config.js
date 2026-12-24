import axios from "axios";
import { localService } from "./localService";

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
    (error) => {
        const { response, config } = error;
        if (response && isEnvelope(response.data)) {
            response.data = { ...response.data, msg: response.data.data?.message || response.data.message };
        }
        // Phiên hết hạn: về trang đăng nhập (trừ chính request đăng nhập bị sai mật khẩu)
        if (response?.status === 401 && config.headers?.Authorization && config.url !== "/login") {
            localService.remove();
            window.location.href = "/signin";
        }
        return Promise.reject(error);
    }
);
