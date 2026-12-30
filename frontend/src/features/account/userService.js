import { https, WITH_COOKIE } from "../../shared/api/config";
import { localService } from "../../shared/utils/localService";

export const userService = {
    /** @returns {Promise<{token: string, role: string}>} */
    postLogin: async (loginForm) => {
        // Gửi trong body dạng form, không để mật khẩu nằm trên URL
        const response = await https.post("/api/v1/auth/login", new URLSearchParams(loginForm), WITH_COOKIE);
        return response.data;
    },

    /** Thu hồi phiên ở server rồi xoá token. Server không trả lời thì vẫn đăng xuất ở máy này. */
    logout: async () => {
        try {
            await https.post("/api/v1/auth/logout", null, WITH_COOKIE);
        } catch (err) {
            console.log("Logout error", err);
        }
        localService.remove();
    },
};
