export const localService = {
    get: () => {
        let dataJson = localStorage.getItem("USER_INFO");
        return JSON.parse(dataJson);
    },
    /** JWT của người đang đăng nhập, null nếu chưa đăng nhập. */
    getToken: () => {
        const token = localService.get();
        return typeof token === "string" ? token : null;
    },
    set: (userInfo) => {
        let dataJson = JSON.stringify(userInfo);
        localStorage.setItem("USER_INFO", dataJson);
    },
    remove: () => {
        localStorage.removeItem("USER_INFO");
    },
}