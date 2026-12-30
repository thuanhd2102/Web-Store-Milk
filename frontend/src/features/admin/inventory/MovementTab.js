import React, { useEffect, useState } from "react";
import { Table, Tag, notification } from "antd";
import { inventoryService } from "../../../shared/api/inventoryService";
import { errorMessage } from "../../../shared/utils/errorMessage";

const PAGE_SIZE = 20;

const TYPES = {
  OPENING: "Tồn đầu",
  RECEIPT: "Nhập hàng",
  DISPOSAL: "Xuất huỷ",
  COUNT: "Kiểm kê",
  SALE: "Bán hàng",
  SALE_RETURN: "Huỷ đơn",
  TRANSFER_OUT: "Chuyển đi",
  TRANSFER_IN: "Nhận chuyển",
  TRANSFER_RETURN: "Huỷ chuyển",
};

const columns = [
  { title: "Thời gian", dataIndex: "createdAt", render: (value) => new Date(value).toLocaleString("vi-VN") },
  { title: "Sản phẩm", dataIndex: "productName" },
  { title: "Loại", dataIndex: "type", render: (type) => TYPES[type] || type },
  {
    title: "Số lượng",
    dataIndex: "quantity",
    render: (quantity) => <span className={quantity > 0 ? "text-success" : "text-danger"}>{quantity > 0 ? `+${quantity}` : quantity}</span>,
  },
  { title: "Tồn sau đó", dataIndex: "balanceAfter" },
  { title: "Mã phiếu / đơn", dataIndex: "refCode" },
  { title: "Người làm", dataIndex: "createdBy", render: (name) => name || "Hệ thống" },
  { title: "Ghi chú", dataIndex: "note" },
];

/** Lịch sử nhập xuất của một kho; product khác null thì chỉ của sản phẩm đó. */
export default function MovementTab({ warehouse, product, onClearProduct }) {
  const [page, setPage] = useState(0);
  const [data, setData] = useState({ items: [], totalItems: 0 });
  const [loading, setLoading] = useState(true);
  const { warehouseId } = warehouse;
  const productId = product?.productId;

  useEffect(() => {
    let stale = false;
    setLoading(true);
    inventoryService.getMovements({ warehouseId, productId, page, size: PAGE_SIZE })
      .then((res) => !stale && setData(res.data))
      .catch((err) => !stale && notification.error({ message: "Không tải được lịch sử", description: errorMessage(err) }))
      .finally(() => !stale && setLoading(false));
    return () => {
      stale = true;
    };
  }, [warehouseId, productId, page]);

  return (
    <>
      {product && (
        <div className="inventory_toolbar">
          <Tag closable onClose={onClearProduct}>{product.name}</Tag>
        </div>
      )}
      <Table rowKey="movementId" columns={columns} dataSource={data.items} loading={loading} scroll={{ x: 1000 }}
        locale={{ emptyText: "Chưa có nhập xuất nào" }}
        pagination={{
          current: page + 1, pageSize: PAGE_SIZE, total: data.totalItems, showSizeChanger: false,
          onChange: (next) => setPage(next - 1),
        }} />
    </>
  );
}
