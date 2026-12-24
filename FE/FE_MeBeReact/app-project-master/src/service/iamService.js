import { https } from "./config";

/** API phân quyền (module iam của BE). */
export const iamService = {
    getMyPermissions: () => https.get("/api/v1/me/permissions"),

    getPermissionGroups: () => https.get("/api/v1/iam/permissions"),

    getRoles: () => https.get("/api/v1/iam/roles"),
    createRole: (data) => https.post("/api/v1/iam/roles", data),
    updateRole: (roleId, data) => https.put(`/api/v1/iam/roles/${roleId}`, data),
    deleteRole: (roleId) => https.delete(`/api/v1/iam/roles/${roleId}`),

    /** @param {string} ids danh sách id cách nhau bằng dấu phẩy */
    getRolesOfUsers: (ids) => https.get("/api/v1/iam/users/roles", { params: { ids } }),
    getUserRoles: (userId) => https.get(`/api/v1/iam/users/${userId}/roles`),
    setUserRoles: (userId, roleIds) => https.put(`/api/v1/iam/users/${userId}/roles`, { roleIds }),

    /** page bắt đầu từ 0 */
    getAudit: (page, size) => https.get("/api/v1/iam/audit", { params: { page, size } }),
};
