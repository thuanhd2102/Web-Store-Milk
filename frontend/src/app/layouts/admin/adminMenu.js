import { hasAnyPermission } from "../../../shared/utils/access";

/** Mỗi khu vực quản trị cần ít nhất một trong các quyền này. */
export const AREAS = {
  dashboard: ["order:read:all"],
  user: ["user:read:all"],
  product: ["product:create", "product:update", "product:delete"],
  order: ["order:read:all"],
  inventory: ["inventory:read"],
  branch: ["branch:manage", "inventory:warehouse:manage"],
  role: ["iam:role:read", "iam:audit:read"],
};

/** Thêm mục menu mới: thêm một dòng ở đây. */
export const ADMIN_MENU = [
  { to: "/admin", label: "Trang chủ", icon: "fa-house", anyOf: AREAS.dashboard, exact: true },
  { to: "/admin/user", label: "Người dùng", icon: "fa-user", anyOf: AREAS.user },
  {
    to: "/admin/product", label: "Sản phẩm", icon: "fa-cube", anyOf: AREAS.product,
    children: [{ to: "/admin/product/add", label: "Thêm sản phẩm mới", anyOf: ["product:create"] }],
  },
  { to: "/admin/order", label: "Đơn hàng", icon: "fa-money-bill", anyOf: AREAS.order },
  { to: "/admin/inventory", label: "Kho hàng", icon: "fa-warehouse", anyOf: AREAS.inventory },
  { to: "/admin/branch", label: "Cửa hàng", icon: "fa-store", anyOf: AREAS.branch },
  { to: "/admin/role", label: "Phân quyền", icon: "fa-user-shield", anyOf: AREAS.role },
];

export const visibleMenu = (access) => ADMIN_MENU.filter((item) => hasAnyPermission(access, item.anyOf));

/** Trang quản trị đầu tiên người này được vào; null nếu không có trang nào. */
export const firstAdminPath = (access) => visibleMenu(access)[0]?.to ?? null;
