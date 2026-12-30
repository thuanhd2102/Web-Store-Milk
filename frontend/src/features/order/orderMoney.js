/** Giá khách đã trả cho một món: có giá sale thì là giá sale. */
export const paidPrice = (item) => (item.salePrice > 0 ? item.salePrice : item.price);

export const formatVnd = (amount) => `${Number(amount || 0).toLocaleString('vi-VN')}đ`;
