import { https } from "./config"

export const meBeSrc = {
    getProduct: () => {
        return https.get(`/api/v1/products/all`);
    },

    /** @param page bắt đầu từ 0. Trả về { items, page, size, totalItems, totalPages } */
    getProductPage: (page, size, name = "") => {
        return https.get(`/api/v1/products`, { params: { page, size, name } });
    },

    getProductById: (productId) => {
        // console.log(productId)
        return https.get(`/api/v1/products/${productId}`);
    },

    getProductBySubCategory: (slug) => {
        return https.get(`/api/v1/products/sub-category/${slug}`);
    },

    getSubCategoryById: (subCateId) => {
        return https.get(`/api/v1/sub-categories/${subCateId}`);
    },

    putSubCatory: (subCateId, data) => {
        return https.put(`/api/v1/sub-categories/${subCateId}`, data);
    },

    deleteSubCategory: (subcategoryId) => {
        return https.delete(`/api/v1/sub-categories/${subcategoryId}`);
    },

    getProductLastest: () => {
        return https.get(`/api/v1/products/newest`)
    },

    getProductBySearch: (search) => {
        return https.get(`/api/v1/products/search?name=${search}`);
    },

    putProduct: (productId, data) => {
        return https.put(`/api/v1/products/${productId}`, data);
    },

    postProduct: (data) => {
        return https.post(`/api/v1/products`, data);
    },

    deleteProduct: (productId) => {
        return https.delete(`/api/v1/products/${productId}`);
    },

    getListCategory: () => {
        return https.get(`/api/v1/categories`);
    },

    getCategoryBySlug: (slug) => {
        return https.get(`/api/v1/categories/slug/${slug}`);
    },

    getCategoryById: (cateId) => {
        return https.get(`/api/v1/categories/${cateId}`);
    },

    putCategory: (cateId, data) => {
        return https.put(`/api/v1/categories/${cateId}`, data);
    },

    postCategory: (data) => {
        return https.post(`/api/v1/categories`, data);
    },

    deleteCategory: (cateId) => {
        return https.delete(`/api/v1/categories/${cateId}`);
    },

    getListSubCategory: () => {
        return https.get(`/api/v1/sub-categories`);
    },

    postSubCategory: (data) => {
        return https.post(`/api/v1/sub-categories`, data);
    },

    getListUser: () => {
        return https.get(`/api/v1/users/all`);
    },

    /** @param page bắt đầu từ 0; role để trống = mọi vai trò */
    getUserPage: (page, size, q = "", role) => {
        return https.get(`/api/v1/users`, { params: { page, size, q, role } });
    },

    getUserById: (user_id) => {
        return https.get(`/api/v1/users/${user_id}`);
    },

    getUserByUserName: (user_name) => {
        return https.get(`/api/v1/users/username/${user_name}`);
    },

    getSearchUserByName: (name) => {
        return https.get(`/api/v1/users/search?name=${name}`);
    },

    userSignUp: (data) => {
        return https.post(`/api/v1/auth/signup`, data)
    },

    postUserForAdmin: (data) => {
        return https.post(`/api/v1/users`, data);
    },

    changePassword: (user_id, data) => {
        return https.put(`/api/v1/users/${user_id}/password`, null, { params: data });
    },

    updateUserProfile: (user_id, data) => {
        return https.put(`/api/v1/users/${user_id}/profile`, data);
    },

    getOrdersOfUser: (userId) => {
        return https.get(`/api/v1/users/${userId}/orders`);
    },

    getTrackingOrder: (userId) => {
        return https.get(`/api/v1/users/${userId}/order-tracking`);
    },

    putUserForAdmin: (user_id, data) => {
        return https.put(`/api/v1/users/${user_id}`, data);
    },

    putUserStatus: (user_id, status) => {
        return https.put(`/api/v1/users/${user_id}/status?status=${status}`);
    },

    getListOrder: () => {
        return https.get(`/api/v1/orders/all`);
    },

    /** @param page bắt đầu từ 0. Trả về { items, page, size, totalItems, totalPages } */
    getOrderPage: (page, size) => {
        return https.get(`/api/v1/orders`, { params: { page, size } });
    },

    getSearchOrderByCode: (code) => {
        return https.get(`/api/v1/orders/code/${code}`);
    },

    createOrder: (data, idempotencyKey) => {
        return https.post(`/api/v1/orders`, data, { headers: { "Idempotency-Key": idempotencyKey } });
    },

    putCancelOrder: (order_id, data) => {
        return https.put(`/api/v1/orders/${order_id}/cancel`, data);
    },

    putStatusOrder: (data) => {
        return https.put(`/api/v1/orders/status`, data);
    },

    getOrderDetail: (orderId) => {
        return https.get(`/api/v1/orders/${orderId}/details`);
    },

    createVNPay: (data, idempotencyKey) => {
        return https.post(`/api/v1/payments/vnpay`, data, { headers: { "Idempotency-Key": idempotencyKey } });
    },

    forgotPassword: (email) => {
        return https.post(`/api/v1/auth/forgot-password?email=${email}`);
    },

    getAddressByUserId: (user_id) => {
        return https.get(`/api/v1/users/${user_id}/addresses`);
    },

    createAddress: (user_id, data) => {
        return https.post(`/api/v1/users/${user_id}/addresses`, data);
    },

    updateAddress: (address_id, data) => {
        return https.put(`/api/v1/addresses/${address_id}`, data);
    },

    deleteAddress: (address_id) => {
        return https.delete(`/api/v1/addresses/${address_id}`);
    },

    setDefaultAddress: (address_id, defaultValue) => {
        return https.put(`/api/v1/addresses/${address_id}/default?defaultValue=${defaultValue}`);
    },

    setAvatar: (userId, data) => {
        return https.put(`/api/v1/users/${userId}/avatar`, data);
    },

    getUserByEmail: (email) => {
        return https.get(`/api/v1/auth/guest-contact`, { params: { email } });
    },

    updateGuestToUser: (data) => {
        return https.post(`/api/v1/auth/signup/guest`, data);
    },

    sendOtp: (email) => {
        return https.post(`/api/v1/auth/otp`, null, { params: { email } });
    },

    checkOtp: (email, otp) => {
        return https.post(`/api/v1/auth/otp/verify`, null, { params: { email, otp } });
    },

    createWishlist: (data) => {
        return https.post(`/api/v1/wishlists`, data);
    },

    getWishlist: () => {
        return https.get(`/api/v1/wishlists`);
    },

    getBestSeller: () => {
        return https.get(`/api/v1/products/best-sellers`);
    }
}
