import React, { useCallback, useEffect, useState } from "react";
import { Button, Input, InputNumber, Segmented, Space, Table, Tag, notification } from "antd";
import { inventoryService } from "../../../shared/api/inventoryService";
import { useAccess } from "../../../shared/utils/access";
import { errorMessage } from "../../../shared/utils/errorMessage";
import AdjustmentModal, { ADJUSTMENTS } from "./AdjustmentModal";

const PAGE_SIZE = 20;
const FILTERS = [
  { value: "ALL", label: "Tất cả" },
  { value: "LOW", label: "Sắp hết" },
  { value: "OUT", label: "Hết hàng" },
];

/** Tồn của một kho. onViewHistory(product): mở lịch sử của sản phẩm đó. */
export default function StockTab({ warehouse, onChanged, onViewHistory }) {
  const { can } = useAccess();
  const canAdjust = can("inventory:adjust") && warehouse.active;
  const [query, setQuery] = useState({ q: "", filter: "ALL", page: 0 });
  const [data, setData] = useState({ items: [], totalItems: 0 });
  const [loading, setLoading] = useState(true);
  const [version, setVersion] = useState(0);
  const [adjusting, setAdjusting] = useState(null);
  const { warehouseId } = warehouse;

  useEffect(() => {
    let stale = false;
    setLoading(true);
    inventoryService.getStock({ warehouseId, ...query, size: PAGE_SIZE })
      .then((res) => !stale && setData(res.data))
      .catch((err) => !stale && notification.error({ message: "Không tải được tồn kho", description: errorMessage(err) }))
      .finally(() => !stale && setLoading(false));
    return () => {
      stale = true;
    };
  }, [warehouseId, query, version]);

  const refresh = useCallback(() => {
    setVersion((v) => v + 1);
    onChanged();
  }, [onChanged]);

  const saveMin = (row, value) => {
    const minStock = Number(value) || 0;
    if (minStock === row.minStock) return;
    inventoryService.setMinStock({ warehouseId, productId: row.productId, minStock })
      .then(refresh)
      .catch((err) => {
        notification.error({ message: "Không lưu được mức tối thiểu", description: errorMessage(err) });
        setVersion((v) => v + 1);
      });
  };

  const columns = [
    {
      title: "Sản phẩm",
      key: "name",
      render: (_, row) => (
        <div className="inventory_product">
          <img src={row.images} alt="" />
          <span>{row.name}</span>
        </div>
      ),
    },
    {
      title: "Tồn",
      dataIndex: "onHand",
      render: (onHand, row) => (
        <Space>
          <strong>{onHand}</strong>
          {onHand === 0 ? <Tag color="red">Hết hàng</Tag>
            : row.minStock > 0 && onHand <= row.minStock && <Tag color="orange">Sắp hết</Tag>}
        </Space>
      ),
    },
    {
      title: "Báo sắp hết khi còn",
      dataIndex: "minStock",
      render: (minStock, row) => (canAdjust
        ? <InputNumber key={`${warehouseId}-${row.productId}-${minStock}-${version}`} min={0} max={1000000} precision={0}
            defaultValue={minStock} aria-label={`Mức tối thiểu ${row.name}`}
            onBlur={(e) => saveMin(row, e.target.value)} onPressEnter={(e) => e.target.blur()} />
        : minStock || "Không báo"),
    },
    {
      title: "",
      key: "history",
      render: (_, row) => <Button size="small" onClick={() => onViewHistory(row)}>Lịch sử</Button>,
    },
  ];

  return (
    <>
      <div className="inventory_toolbar">
        <Input.Search allowClear placeholder="Tìm sản phẩm" style={{ width: 240 }}
          onSearch={(q) => setQuery((prev) => ({ ...prev, q, page: 0 }))} />
        <Segmented options={FILTERS} value={query.filter}
          onChange={(filter) => setQuery((prev) => ({ ...prev, filter, page: 0 }))} />
        {canAdjust && (
          <Space className="inventory_toolbar-end">
            {Object.entries(ADJUSTMENTS).map(([type, { title }]) => (
              <Button key={type} type={type === "RECEIPT" ? "primary" : "default"} onClick={() => setAdjusting(type)}>
                {title}
              </Button>
            ))}
          </Space>
        )}
      </div>
      <Table rowKey="productId" columns={columns} dataSource={data.items} loading={loading} scroll={{ x: 700 }}
        locale={{ emptyText: query.filter === "LOW" ? "Không có sản phẩm nào sắp hết" : "Không có sản phẩm" }}
        pagination={{
          current: query.page + 1, pageSize: PAGE_SIZE, total: data.totalItems, showSizeChanger: false,
          onChange: (page) => setQuery((prev) => ({ ...prev, page: page - 1 })),
        }} />
      {adjusting && (
        <AdjustmentModal type={adjusting} warehouse={warehouse} onClose={() => setAdjusting(null)}
          onSaved={() => {
            setAdjusting(null);
            refresh();
          }} />
      )}
    </>
  );
}
