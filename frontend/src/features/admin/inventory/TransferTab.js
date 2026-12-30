import React, { useCallback, useEffect, useState } from "react";
import { Button, Input, InputNumber, Modal, Popconfirm, Select, Space, Table, Tag, notification } from "antd";
import { inventoryService } from "../../../shared/api/inventoryService";
import { useAccess } from "../../../shared/utils/access";
import { errorMessage } from "../../../shared/utils/errorMessage";
import ProductLines, { linesReady } from "./ProductLines";

const PAGE_SIZE = 20;

const STATUS = {
  DRAFT: { label: "Chờ xuất" },
  SHIPPED: { label: "Đang chuyển", color: "blue" },
  RECEIVED: { label: "Đã nhận", color: "green" },
  CANCELLED: { label: "Đã huỷ", color: "red" },
};

const STATUS_OPTIONS = [
  { value: "", label: "Mọi trạng thái" },
  ...Object.entries(STATUS).map(([value, { label }]) => ({ value, label })),
];

function CreateModal({ warehouses, from, onClose, onSaved }) {
  const active = warehouses.filter((w) => w.active);
  const [fromId, setFromId] = useState(from?.active ? from.warehouseId : undefined);
  const [toId, setToId] = useState();
  const [note, setNote] = useState("");
  const [lines, setLines] = useState([]);
  const [saving, setSaving] = useState(false);
  const toOptions = (list) => list.map((w) => ({ value: w.warehouseId, label: w.name }));
  const tooMany = lines.some((line) => line.quantity > line.onHand);

  const handleSave = () => {
    setSaving(true);
    inventoryService.createTransfer({
      fromWarehouseId: fromId, toWarehouseId: toId, note: note || null,
      lines: lines.map(({ productId, quantity }) => ({ productId, quantity })),
    })
      .then((res) => {
        notification.success({ message: `Đã tạo phiếu ${res.data.code}`, description: "Bấm Xuất hàng khi hàng rời kho." });
        onSaved();
      })
      .catch((err) => {
        notification.error({ message: "Không tạo được phiếu", description: errorMessage(err) });
        setSaving(false);
      });
  };

  return (
    <Modal open title="Tạo phiếu chuyển kho" okText="Tạo phiếu" cancelText="Huỷ" width={640} maskClosable={false}
      onOk={handleSave} onCancel={onClose} confirmLoading={saving}
      okButtonProps={{ disabled: !fromId || !toId || !linesReady(lines) || tooMany }}>
      <div className="inventory_toolbar">
        <Select style={{ flex: 1 }} placeholder="Kho đi" value={fromId} aria-label="Kho đi"
          options={toOptions(active.filter((w) => w.accessible && w.warehouseId !== toId))}
          onChange={(id) => {
            setFromId(id);
            setLines([]); // tồn hiện ở từng dòng là của kho cũ
          }} />
        <Select style={{ flex: 1 }} placeholder="Kho đến" value={toId} aria-label="Kho đến"
          options={toOptions(active.filter((w) => w.warehouseId !== fromId))} onChange={setToId} />
      </div>
      <ProductLines warehouseId={fromId} lines={lines} onChange={setLines} quantityLabel="Số chuyển" />
      {tooMany && <p className="text-danger">Số chuyển không được nhiều hơn tồn của kho đi.</p>}
      <label htmlFor="transfer-note">Ghi chú</label>
      <Input id="transfer-note" value={note} maxLength={255} onChange={(e) => setNote(e.target.value)} />
    </Modal>
  );
}

function ReceiveModal({ transfer, onClose, onSaved }) {
  const [received, setReceived] = useState(() =>
    Object.fromEntries(transfer.lines.map((line) => [line.productId, line.quantity])));
  const [note, setNote] = useState("");
  const [saving, setSaving] = useState(false);
  const missing = transfer.lines.some((line) => received[line.productId] < line.quantity);
  const incomplete = transfer.lines.some((line) => received[line.productId] === null);

  const handleSave = () => {
    setSaving(true);
    inventoryService.receiveTransfer(transfer.transferId, {
      lines: transfer.lines.map(({ productId }) => ({ productId, quantity: received[productId] })), note: note || null,
    })
      .then(() => {
        notification.success({ message: `Đã nhận hàng phiếu ${transfer.code}` });
        onSaved();
      })
      .catch((err) => {
        notification.error({ message: "Không nhận được hàng", description: errorMessage(err) });
        setSaving(false);
      });
  };

  return (
    <Modal open title={`Nhận hàng vào ${transfer.toName}`} okText="Xác nhận đã nhận" cancelText="Huỷ" maskClosable={false}
      onOk={handleSave} onCancel={onClose} confirmLoading={saving}
      okButtonProps={{ disabled: incomplete || (missing && !note.trim()) }}>
      {transfer.lines.map((line) => (
        <div key={line.productId} className="inventory_line">
          <div className="inventory_line-name">
            {line.productName}
            <div className="inventory_code">Đã xuất: {line.quantity}</div>
          </div>
          <InputNumber min={0} max={line.quantity} precision={0} value={received[line.productId]}
            aria-label={`Số thực nhận ${line.productName}`}
            onChange={(value) => setReceived((prev) => ({ ...prev, [line.productId]: value }))} />
        </div>
      ))}
      <label htmlFor="receive-note">{missing ? "Lý do thiếu hàng (bắt buộc)" : "Ghi chú"}</label>
      <Input id="receive-note" value={note} maxLength={255} onChange={(e) => setNote(e.target.value)} />
    </Modal>
  );
}

export default function TransferTab({ warehouses, warehouse, onChanged }) {
  const { can } = useAccess();
  const [query, setQuery] = useState({ status: "", page: 0 });
  const [data, setData] = useState({ items: [], totalItems: 0 });
  const [loading, setLoading] = useState(true);
  const [version, setVersion] = useState(0);
  const [creating, setCreating] = useState(false);
  const [receiving, setReceiving] = useState(null);
  const [busyId, setBusyId] = useState(null);

  useEffect(() => {
    let stale = false;
    setLoading(true);
    inventoryService.getTransfers({ status: query.status || undefined, page: query.page, size: PAGE_SIZE })
      .then((res) => !stale && setData(res.data))
      .catch((err) => !stale && notification.error({ message: "Không tải được phiếu chuyển", description: errorMessage(err) }))
      .finally(() => !stale && setLoading(false));
    return () => {
      stale = true;
    };
  }, [query, version]);

  const refresh = useCallback(() => {
    setCreating(false);
    setReceiving(null);
    setVersion((v) => v + 1);
    onChanged();
  }, [onChanged]);

  const act = (transfer, call, done, failed) => {
    setBusyId(transfer.transferId);
    return call(transfer.transferId)
      .then(() => notification.success({ message: `${done} ${transfer.code}` }))
      .catch((err) => notification.error({ message: failed, description: errorMessage(err) }))
      .finally(() => {
        setBusyId(null);
        refresh();
      });
  };

  const columns = [
    {
      title: "Phiếu",
      dataIndex: "code",
      render: (code, row) => (
        <>
          <div>{code}</div>
          <div className="inventory_code">{new Date(row.createdAt).toLocaleString("vi-VN")}</div>
        </>
      ),
    },
    { title: "Từ", dataIndex: "fromName" },
    { title: "Đến", dataIndex: "toName" },
    {
      title: "Hàng",
      dataIndex: "lines",
      render: (lines, row) => (
        <>
          {lines.map((line) => (
            <div key={line.productId}>
              {line.productName}: {line.quantity}
              {line.receivedQuantity !== null && line.receivedQuantity < line.quantity
                && <span className="text-danger"> (nhận {line.receivedQuantity})</span>}
            </div>
          ))}
          {(row.note || row.receiveNote) && <div className="inventory_code">{[row.note, row.receiveNote].filter(Boolean).join(". ")}</div>}
        </>
      ),
    },
    { title: "Trạng thái", dataIndex: "status", render: (status) => <Tag color={STATUS[status].color}>{STATUS[status].label}</Tag> },
    {
      title: "Thao tác",
      key: "action",
      render: (_, row) => (
        <Space>
          {row.canShip && (
            <Popconfirm title="Xuất hàng khỏi kho đi?" description={`Tồn của ${row.fromName} sẽ giảm.`} okText="Xuất hàng" cancelText="Không"
              onConfirm={() => act(row, inventoryService.shipTransfer, "Đã xuất phiếu", "Không xuất được hàng")}>
              <Button size="small" type="primary" disabled={busyId === row.transferId}>Xuất hàng</Button>
            </Popconfirm>
          )}
          {row.canReceive && <Button size="small" type="primary" onClick={() => setReceiving(row)}>Nhận hàng</Button>}
          {row.canCancel && (
            <Popconfirm title={`Huỷ phiếu ${row.code}?`} okText="Huỷ phiếu" cancelText="Không" okButtonProps={{ danger: true }}
              description={row.status === "SHIPPED" ? `Hàng sẽ quay về ${row.fromName}.` : "Phiếu chưa xuất nên tồn không đổi."}
              onConfirm={() => act(row, inventoryService.cancelTransfer, "Đã huỷ phiếu", "Không huỷ được phiếu")}>
              <Button size="small" danger disabled={busyId === row.transferId}>Huỷ</Button>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  return (
    <>
      <div className="inventory_toolbar">
        <Select style={{ width: 180 }} options={STATUS_OPTIONS} value={query.status} aria-label="Trạng thái"
          onChange={(status) => setQuery({ status, page: 0 })} />
        {can("inventory:transfer") && (
          <Button className="inventory_toolbar-end" type="primary" onClick={() => setCreating(true)}>Tạo phiếu chuyển</Button>
        )}
      </div>
      <Table rowKey="transferId" columns={columns} dataSource={data.items} loading={loading} scroll={{ x: 1000 }}
        locale={{ emptyText: "Chưa có phiếu chuyển nào" }}
        pagination={{
          current: query.page + 1, pageSize: PAGE_SIZE, total: data.totalItems, showSizeChanger: false,
          onChange: (page) => setQuery((prev) => ({ ...prev, page: page - 1 })),
        }} />
      {creating && <CreateModal warehouses={warehouses} from={warehouse} onClose={() => setCreating(false)} onSaved={refresh} />}
      {receiving && <ReceiveModal transfer={receiving} onClose={() => setReceiving(null)} onSaved={refresh} />}
    </>
  );
}
