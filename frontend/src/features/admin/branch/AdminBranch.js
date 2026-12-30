import React, { useCallback, useEffect, useState } from "react";
import { Button, Popconfirm, Space, Table, Tabs, Tag, notification } from "antd";
import "../inventory/Inventory.css";
import { branchService, inventoryService } from "../../../shared/api/inventoryService";
import { useAccess } from "../../../shared/utils/access";
import { errorMessage } from "../../../shared/utils/errorMessage";
import { BranchModal, StaffModal, WarehouseModal, staffName } from "./BranchModals";

const nameColumn = {
  title: "Tên",
  key: "name",
  render: (_, row) => (
    <>
      <div>{row.name} {row.onlineSource && <Tag color="green">Bán online</Tag>} {!row.active && <Tag>Đã ngừng</Tag>}</div>
      <div className="inventory_code">{row.code}</div>
    </>
  ),
};

export default function AdminBranch() {
  const { can } = useAccess();
  const canBranch = can("branch:manage");
  const canWarehouse = can("inventory:warehouse:manage");
  const [branches, setBranches] = useState([]);
  const [warehouses, setWarehouses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [modal, setModal] = useState(null); // { type, item }

  const load = useCallback(() => {
    setLoading(true);
    return Promise.all([
      canBranch ? branchService.getAll() : { data: [] },
      canWarehouse ? inventoryService.getWarehouses() : { data: [] },
    ])
      .then(([branchRes, warehouseRes]) => {
        setBranches(branchRes.data);
        setWarehouses(warehouseRes.data);
      })
      .catch((err) => notification.error({ message: "Không tải được danh sách", description: errorMessage(err) }))
      .finally(() => setLoading(false));
  }, [canBranch, canWarehouse]);

  useEffect(() => {
    load();
  }, [load]);

  const close = () => setModal(null);
  const saved = () => {
    close();
    load();
  };

  const sellOnlineFrom = (warehouse) => inventoryService.setOnlineSource(warehouse.warehouseId)
    .then(() => {
      notification.success({ message: `Website bán từ ${warehouse.name}` });
      load();
    })
    .catch((err) => notification.error({ message: "Không đổi được kho online", description: errorMessage(err) }));

  const branchColumns = [
    nameColumn,
    { title: "Địa chỉ", dataIndex: "address" },
    { title: "Điện thoại", dataIndex: "phone" },
    { title: "Nhân viên", dataIndex: "staff", render: (staff) => staff.map(staffName).join(", ") || "Chưa gán" },
    {
      title: "Thao tác",
      key: "action",
      render: (_, row) => (
        <Space>
          <Button size="small" onClick={() => setModal({ type: "branch", item: row })}>Sửa</Button>
          <Button size="small" onClick={() => setModal({ type: "staff", item: row })}>Nhân viên</Button>
        </Space>
      ),
    },
  ];

  const warehouseColumns = [
    nameColumn,
    { title: "Cửa hàng", dataIndex: "branchName", render: (name) => name || "Kho tổng" },
    { title: "Địa chỉ", dataIndex: "address" },
    { title: "Tổng tồn", dataIndex: "totalOnHand", render: (total) => total ?? "Không có quyền xem" },
    {
      title: "Thao tác",
      key: "action",
      render: (_, row) => (
        <Space>
          <Button size="small" onClick={() => setModal({ type: "warehouse", item: row })}>Sửa</Button>
          {!row.onlineSource && row.active && (
            <Popconfirm title={`Website bán từ ${row.name}?`} okText="Đổi kho" cancelText="Không"
              description="Số lượng trên web sẽ đổi theo tồn của kho này ngay lập tức." onConfirm={() => sellOnlineFrom(row)}>
              <Button size="small">Dùng để bán online</Button>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  const table = (type, addLabel, columns, data, key) => (
    <>
      <div className="inventory_toolbar">
        <Button className="inventory_toolbar-end" type="primary" onClick={() => setModal({ type, item: {} })}>{addLabel}</Button>
      </div>
      <Table rowKey={key} columns={columns} dataSource={data} loading={loading} pagination={false} scroll={{ x: 800 }} />
    </>
  );

  const tabs = [
    canBranch && { key: "branches", label: "Cửa hàng", children: table("branch", "Thêm cửa hàng", branchColumns, branches, "branchId") },
    canWarehouse && { key: "warehouses", label: "Kho", children: table("warehouse", "Thêm kho", warehouseColumns, warehouses, "warehouseId") },
  ].filter(Boolean);

  return (
    <div className="inventory">
      <h1>Cửa hàng và kho</h1>
      <Tabs items={tabs} />
      {modal?.type === "branch" && <BranchModal branch={modal.item} onClose={close} onSaved={saved} />}
      {modal?.type === "staff" && <StaffModal branch={modal.item} onClose={close} onSaved={saved} />}
      {modal?.type === "warehouse" && <WarehouseModal warehouse={modal.item} branches={branches} onClose={close} onSaved={saved} />}
    </div>
  );
}
