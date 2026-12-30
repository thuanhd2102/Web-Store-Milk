import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { iamService } from "../api/iamService";

/**
 * Quyền của người đang đăng nhập, dùng để ẩn/hiện menu, trang, nút.
 * Chỉ để dễ dùng: BE vẫn luôn tự kiểm tra quyền.
 */

export const hasPermission = (access, code) =>
    Boolean(access && (access.superAdmin || access.permissions.includes(code)));

export const hasAnyPermission = (access, codes) => codes.some((code) => hasPermission(access, code));

/** BE chỉ cho cấp/gỡ/sửa vai trò khi mình có đủ mọi quyền của vai trò đó. */
export const coversRole = (access, role) =>
    role.superAdmin ? Boolean(access?.superAdmin) : role.permissions.every((code) => hasPermission(access, code));

const AccessContext = createContext(null);

export const useAccess = () => useContext(AccessContext);

export function AccessProvider({ children }) {
    const [access, setAccess] = useState(null);
    const [error, setError] = useState(null);

    const reload = useCallback(() => {
        setError(null);
        return iamService.getMyPermissions()
            .then((res) => setAccess(res.data))
            .catch(setError);
    }, []);

    useEffect(() => {
        reload();
    }, [reload]);

    const value = useMemo(() => ({
        access,
        error,
        reload,
        can: (code) => hasPermission(access, code),
        covers: (role) => coversRole(access, role),
    }), [access, error, reload]);

    return <AccessContext.Provider value={value}>{children}</AccessContext.Provider>;
}
