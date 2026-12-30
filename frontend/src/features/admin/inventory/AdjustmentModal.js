import React, { useState } from "react";
import { Input, Modal, notification } from "antd";
import { inventoryService } from "../../../shared/api/inventoryService";
import { errorMessage } from "../../../shared/utils/errorMessage";
import ProductLines, { linesReady } from "./ProductLines";

export const ADJUSTMENTS = {
  RECEIPT: { title: "Nhập hàng", quantity: "Số nhập", reason: "Nhập từ nhà cung cấp A" },
  DISPOSAL: { title: "Xuất huỷ", quantity: "Số huỷ", reason: "Hàng vỡ, hết hạn" },
  COUNT: { title: "Kiểm kê", quantity: "Số đếm được", reason: "Kiểm kê cuối tháng" },
};

/** Phiếu nhập, xuất huỷ, kiểm kê cho một kho. */
export default function AdjustmentModal({ type, warehouse, onClose, onSaved }) {
  const { title, quantity, reason: example } = ADJUSTMENTS[type];
  const [lines, setLines] = useState([]);
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);
  const isCount = type === "COUNT";

  const handleSave = () => {
    setSaving(true);
    inventoryService.adjust({
      warehouseId: warehouse.warehouseId,
      type,
      reason,
      // Kiểm kê gửi kèm tồn lúc bắt đầu đếm: hàng bán trong lúc đếm không thành chênh lệch
      lines: lines.map((line) => ({
        productId: line.productId, quantity: line.quantity, expected: isCount ? line.onHand : undefined,
      })),
    })
      .then((res) => {
        notification.success({ message: `Đã ghi phiếu ${res.data.refCode}` });
        onSaved();
      })
      .catch((err) => {
        notification.error({ message: `Không ghi được phiếu`, description: errorMessage(err) });
        setSaving(false);
      });
  };

  return (
    <Modal open title={`${title}: ${warehouse.name}`} okText="Ghi phiếu" cancelText="Huỷ" width={640}
      onOk={handleSave} onCancel={onClose} confirmLoading={saving} maskClosable={false}
      okButtonProps={{ disabled: !linesReady(lines) || !reason.trim() }}>
      <ProductLines warehouseId={warehouse.warehouseId} lines={lines} onChange={setLines}
        quantityLabel={quantity} min={isCount ? 0 : 1} />
      <label htmlFor="adjustment-reason">Lý do</label>
      <Input id="adjustment-reason" value={reason} maxLength={255} placeholder={example}
        onChange={(e) => setReason(e.target.value)} />
    </Modal>
  );
}
