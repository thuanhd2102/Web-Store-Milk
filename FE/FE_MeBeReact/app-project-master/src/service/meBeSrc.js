import { https } from "./config"

export const meBeSrc = {
    getInventory: () => {
        return https.get(`/inventory/list`);
    },

    getProduct: () => {
        return https.get(`/product/list`);
    },

    /** @param page bắt đầu từ 0. Trả về { items, page, size, totalItems, totalPages } */
    getProductPage: (page, size, name = "") => {
        return https.get(`/product/page`, { params: { page, size, name } });
    },

    getProductById: (productId) => {
        // console.log(productId)
        return https.get(`/product/${productId}`);
    },

    getProductBySubCategory: (slug) => {
        return https.get(`/product/list_subcate=${slug}`);
    },

    getSubCategoryById: (subCateId) => {
        return https.get(`/sub_category/sub_cateId=${subCateId}`);
    },

    putSubCatory: (subCateId, data) => {
        return https.put(`/sub_category/update_sub_cate/subId=${subCateId}`, data);
    },

    deleteSubCategory: (subcategoryId) => {
        return https.delete(`/sub_category/delete/subId=${subcategoryId}`);
    },

    getProductLastest: () => {
        return https.get(`/product/list/create_at_desc`)
    },

    getProductBySearch: (search) => {
        return https.get(`/product/search?name=${search}`);
    },

    putProduct: (productId, data) => {
        return https.put(`/product/update_product=${productId}`, data);
    },

    postProduct: (data) => {
        return https.post(`/product/create_product`, data);
    },

    deleteProduct: (productId) => {
        return https.delete(`/product/delete_real/product_id=${productId}`);
    },

    getListCategory: () => {
        return https.get(`/category/list`);
    },

    getCategoryByName: (name) => {
        return https.get(`/category/name=${name}`);
    },

    getCategoryBySlug: (slug) => {
        return https.get(`/category/slug=${slug}`);
    },

    getCategoryById: (cateId) => {
        return https.get(`/category/cateId=${cateId}`);
    },

    putCategory: (cateId, data) => {
        return https.put(`/category/update_cate/cateId=${cateId}`, data);
    },

    postCategory: (data) => {
        return https.post(`/category/create_cate`, data);
    },

    deleteCategory: (cateId) => {
        return https.delete(`/category/delete_cate/cateId=${cateId}`);
    },

    getListSubCategory: () => {
        return https.get(`/sub_category/list_all`);
    },

    postSubCategory: (data) => {
        return https.post(`/sub_category/create_sub_cate`, data);
    },

    getListUser: () => {
        return https.get(`/user/list`);
    },

    /** @param page bắt đầu từ 0; role để trống = mọi vai trò */
    getUserPage: (page, size, q = "", role) => {
        return https.get(`/user/page`, { params: { page, size, q, role } });
    },

    getUserById: (user_id) => {
        return https.get(`/user/${user_id}`);
    },

    getUserByUserName: (user_name) => {
        return https.get(`/user/username=${user_name}`);
    },

    getSearchUserByName: (name) => {
        return https.get(`/user/search_name?name=${name}`);
    },

    userSignUp: (data) => {
        return https.post(`/user/signup`, data)
    },

    postUserForAdmin: (data) => {
        return https.post(`/user/admin/signup`, data);
    },

    changePassword: (user_id, data) => {
        return https.put(`/user/change_password/uId=${user_id}`, null, { params: data });
    },

    updateUserProfile: (user_id, data) => {
        return https.put(`/user/update/${user_id}`, data);
    },

    getOrdersOfUser: (userId) => {
        return https.get(`/order/userId=${userId}`);
    },

    getTrackingOrder: (userId) => {
        return https.get(`/user/tracking/${userId}`);
    },

    putUserForAdmin: (user_id, data) => {
        return https.put(`/user/update_admin/uId=${user_id}`, data);
    },

    putUserStatus: (user_id, status) => {
        return https.put(`/user/set_status/uId=${user_id}?status=${status}`);
    },

    getListOrder: () => {
        return https.get(`/order/list`);
    },

    /** @param page bắt đầu từ 0. Trả về { items, page, size, totalItems, totalPages } */
    getOrderPage: (page, size) => {
        return https.get(`/order/page`, { params: { page, size } });
    },

    getSearchOrderByCode: (code) => {
        return https.get(`/order/code=${code}`);
    },

    createOrder: (data, idempotencyKey) => {
        return https.post(`/order/create_cod`, data, { headers: { "Idempotency-Key": idempotencyKey } });
    },

    createOrderVnPay: (data) => {
        return https.post(`/order/create_vnpay`, data);
    },

    putCancelOrder: (order_id, data) => {
        return https.put(`/order/cancel/orId=${order_id}`, data);
    },

    putStatusOrder: (data) => {
        return https.put(`/order/status`, data);
    },

    getOrderDetail: (orderId) => {
        return https.get(`/order_details/list/orderId=${orderId}`);
    },

    createVNPay: (data, idempotencyKey) => {
        return https.post(`api/payment/create`, data, { headers: { "Idempotency-Key": idempotencyKey } });
    },

    forgotPassword: (email) => {
        return https.post(`/forgot_password/email?email=${email}`);
    },

    getAddressByUserId: (user_id) => {
        return https.get(`/address/list/${user_id}`);
    },

    createAddress: (user_id, data) => {
        return https.post(`/address/create/${user_id}`, data);
    },

    updateAddress: (address_id, data) => {
        return https.put(`/address/update/${address_id}`, data);
    },

    deleteAddress: (address_id) => {
        return https.delete(`/address/delete/${address_id}`);
    },

    setDefaultAddress: (address_id, defaultValue) => {
        return https.put(`/address/update/default/${address_id}?defaultValue=${defaultValue}`);
    },

    setAvatar: (userId, data) => {
        return https.put(`/user/update_avatar/${userId}`, data);
    },

    getUserByEmail: (email) => {
        return https.get(`/user/check_email_guest`, { params: { email } });
    },

    updateGuestToUser: (data) => {
        return https.post(`/user/signup_guest`, data);
    },

    sendOtp: (email) => {
        return https.post(`/user/send_otp_mail`, null, { params: { email } });
    },

    checkOtp: (email, otp) => {
        return https.post(`/user/check_otp`, null, { params: { email, otp } });
    },

    createWishlist: (data) => {
        return https.post(`/wishlist/create`, data);
    },

    getWishlist: () => {
        return https.get(`/wishlist/list`);
    },

    getBestSeller: () => {
        return https.get(`/product/list/best_seller`);
    }
}
