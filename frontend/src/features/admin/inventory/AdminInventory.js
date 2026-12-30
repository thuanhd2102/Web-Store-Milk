import React, { useCallback, useEffect, useState } from "react";
import { Button, Result, Select, Spin, Tabs } from "antd";
import "./Inventory.css";
import { inventoryService } from "../../../shared/api/inventoryService";
import { errorMessage } from "../../../shared/utils/errorMessage";
import StockTab from "./StockTab";
import MovementTab from "./MovementTab";
import TransferTab from "./TransferTab";

export default function AdminInventory() {
  const [warehouses, setWarehouses] = useState(null);
  const [error, setError] = useState(null);
  const [warehouseId, setWarehouseId] = useState(null);
  const [tab, setTab] = useState("stock");
  const [product, setProduct] = useState(null);

  const load = useCallback(() => inventoryService.getWarehouses()
    .then((res) => {
      setError(null);
      setWarehouses(res.data);
      const mine = res.data.filter((w) => w.accessible);
      setWarehouseId((current) => current ?? (mine.find((w) => w.active) || mine[0])?.warehouseId ?? null);
    })
    .catch(setError), []);

  useEffect(() => {
    load();
  }, [load]);

  if (!warehouses) {
    return error
      ? <Result status="error" title="Không tải được danh sách kho" subTitle={errorMessage(error)} extra={<Button onClick={load}>Thử lại</Button>} />
      : <div className="text-center p-5"><Spin size="large" /></div>;
  }

  const mine = warehouses.filter((w) => w.accessible);
  const warehouse = mine.find((w) => w.warehouseId === warehouseId);
  if (!warehouse) {
    return <Result status="info" title="Bạn chưa được gán vào cửa hàng nào" subTitle="Liên hệ quản trị viên để được gán vào cửa hàng của bạn." />;
  }

  const tabs = [
    {
      key: "stock",
      label: "Tồn kho",
      children: <StockTab key={warehouseId} warehouse={warehouse} onChanged={load}
        onViewHistory={(row) => {
          setProduct(row);
          setTab("movements");
        }} />,
    },
    {
      key: "movements",
      label: "Lịch sử nhập xuất",
      children: <MovementTab key={`${warehouseId}-${product?.productId}`} warehouse={warehouse} product={product}
        onClearProduct={() => setProduct(null)} />,
    },
    {
      key: "transfers",
      label: "Chuyển kho",
      children: <TransferTab warehouses={warehouses} warehouse={warehouse} onChanged={load} />,
    },
  ];

  return (
    <div className="inventory">
      <h1>Kho hàng</h1>
      <div className="inventory_toolbar">
        <Select style={{ minWidth: 280 }} value={warehouseId} aria-label="Kho" onChange={setWarehouseId}
          options={mine.map((w) => ({
            value: w.warehouseId,
            label: `${w.name}${w.onlineSource ? " (bán online)" : ""}${w.active ? "" : " (đã ngừng)"}`,
          }))} />
        <span>Tổng tồn: <strong>{warehouse.totalOnHand}</strong></span>
        {warehouse.lowStockCount > 0 && <span className="text-danger">{warehouse.lowStockCount} sản phẩm sắp hết</span>}
      </div>
      <Tabs items={tabs} activeKey={tab} onChange={setTab} destroyInactiveTabPane />
    </div>
  );
}
