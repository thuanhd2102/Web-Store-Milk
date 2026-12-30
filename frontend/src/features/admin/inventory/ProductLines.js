import React, { useEffect, useState } from "react";
import { Button, InputNumber, Select } from "antd";
import { inventoryService } from "../../../shared/api/inventoryService";

/**
 * Danh sách sản phẩm và số lượng của một phiếu.
 * lines: [{ productId, name, onHand, quantity }], onHand là tồn ở kho lúc thêm dòng.
 */
export default function ProductLines({ warehouseId, lines, onChange, quantityLabel, min = 1 }) {
  const [q, setQ] = useState("");
  const [options, setOptions] = useState([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!warehouseId) return undefined;
    let stale = false;
    setLoading(true);
    const timer = setTimeout(() => {
      inventoryService.getStock({ warehouseId, q, size: 20 })
        .then((res) => !stale && setOptions(res.data.items))
        .catch(() => !stale && setOptions([]))
        .finally(() => !stale && setLoading(false));
    }, 300);
    return () => {
      stale = true;
      clearTimeout(timer);
    };
  }, [warehouseId, q]);

  const add = (productId) => {
    const product = options.find((p) => p.productId === productId);
    setQ("");
    onChange([...lines, { productId, name: product.name, onHand: product.onHand, quantity: null }]);
  };

  const setQuantity = (productId, quantity) =>
    onChange(lines.map((line) => (line.productId === productId ? { ...line, quantity } : line)));

  return (
    <>
      <Select
        showSearch
        value={null}
        searchValue={q}
        onSearch={setQ}
        onSelect={add}
        filterOption={false}
        loading={loading}
        disabled={!warehouseId}
        placeholder={warehouseId ? "Tìm và thêm sản phẩm" : "Chọn kho trước"}
        notFoundContent={loading ? "Đang tìm..." : "Không có sản phẩm phù hợp"}
        style={{ width: "100%", marginBottom: 12 }}
        options={options.filter((p) => !lines.some((line) => line.productId === p.productId))
          .map((p) => ({ value: p.productId, label: `${p.name} (tồn ${p.onHand})` }))}
      />
      {lines.map((line) => (
        <div key={line.productId} className="inventory_line">
          <div className="inventory_line-name">
            {line.name}
            <div className="inventory_code">Tồn hiện tại: {line.onHand}</div>
          </div>
          <InputNumber min={min} max={1000000} precision={0} value={line.quantity} placeholder={quantityLabel}
            aria-label={`${quantityLabel} ${line.name}`} onChange={(value) => setQuantity(line.productId, value)} />
          <Button size="small" onClick={() => onChange(lines.filter((l) => l.productId !== line.productId))}>Bỏ</Button>
        </div>
      ))}
    </>
  );
}

export const linesReady = (lines) => lines.length > 0 && lines.every((line) => line.quantity !== null);
