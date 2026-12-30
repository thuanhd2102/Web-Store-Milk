import { https } from "./config";

/** API cửa hàng và kho (module branch, inventory của BE). page bắt đầu từ 0. */
export const branchService = {
    getAll: () => https.get("/api/v1/branches"),
    getStaffCandidates: () => https.get("/api/v1/branches/staff-candidates"),
    create: (data) => https.post("/api/v1/branches", data),
    update: (id, data) => https.put(`/api/v1/branches/${id}`, data),
    setStaff: (id, userIds) => https.put(`/api/v1/branches/${id}/staff`, { userIds }),
};

export const inventoryService = {
    getWarehouses: () => https.get("/api/v1/warehouses"),
    createWarehouse: (data) => https.post("/api/v1/warehouses", data),
    updateWarehouse: (id, data) => https.put(`/api/v1/warehouses/${id}`, data),
    setOnlineSource: (id) => https.put(`/api/v1/warehouses/${id}/online-source`),

    getStock: (params) => https.get("/api/v1/stock", { params }),
    getMovements: (params) => https.get("/api/v1/stock/movements", { params }),
    adjust: (data) => https.post("/api/v1/stock/adjustments", data),
    setMinStock: (data) => https.put("/api/v1/stock/min", data),

    getTransfers: (params) => https.get("/api/v1/stock-transfers", { params }),
    createTransfer: (data) => https.post("/api/v1/stock-transfers", data),
    shipTransfer: (id) => https.post(`/api/v1/stock-transfers/${id}/ship`),
    receiveTransfer: (id, data) => https.post(`/api/v1/stock-transfers/${id}/receive`, data),
    cancelTransfer: (id) => https.post(`/api/v1/stock-transfers/${id}/cancel`),
};
