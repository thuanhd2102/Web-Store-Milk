import { https } from "./config";

export const userService = {
    /** @returns {Promise<{token: string, role: string}>} */
    postLogin: async (loginForm) => {
        // Gửi trong body dạng form, không để mật khẩu nằm trên URL
        const response = await https.post("/login", new URLSearchParams(loginForm));
        return response.data;
    },
};
