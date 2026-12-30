import React, { useEffect, useState } from "react";
import { Form, Input, Modal, Select, Spin, Switch, notification } from "antd";
import { branchService, inventoryService } from "../../../shared/api/inventoryService";
import { errorMessage, fieldErrors } from "../../../shared/utils/errorMessage";

const CODE_RULES = (max) => [{
  required: true, pattern: new RegExp(`^[A-Z0-9_-]{2,${max}}$`),
  message: `Mã gồm 2-${max} chữ không dấu, số, gạch ngang hoặc gạch dưới`,
}];

/** Form chung cho cửa hàng và kho. save(values) trả về promise. */
function EditModal({ title, initial, codeMax, codeExample, save, onClose, onSaved, children }) {
  const [form] = Form.useForm();
  const [saving, setSaving] = useState(false);

  const handleFinish = (values) => {
    setSaving(true);
    save({ ...values, version: initial.version })
      .then(() => {
        notification.success({ message: "Đã lưu" });
        onSaved();
      })
      .catch((err) => {
        form.setFields(Object.entries(fieldErrors(err)).map(([name, error]) => ({ name, errors: [error] })));
        notification.error({ message: "Không lưu được", description: errorMessage(err) });
        setSaving(false);
      });
  };

  return (
    <Modal open title={title} okText="Lưu" cancelText="Huỷ" maskClosable={false}
      onOk={() => form.submit()} onCancel={onClose} confirmLoading={saving}>
      <Form form={form} layout="vertical" initialValues={{ active: true, ...initial }} onFinish={handleFinish}>
        <Form.Item name="name" label="Tên" rules={[{ required: true, whitespace: true, message: "Vui lòng nhập tên" }]}>
          <Input maxLength={100} />
        </Form.Item>
        <Form.Item name="code" label="Mã" normalize={(value) => value.toUpperCase()} rules={CODE_RULES(codeMax)}>
          <Input maxLength={codeMax} placeholder={codeExample} />
        </Form.Item>
        <Form.Item name="address" label="Địa chỉ">
          <Input maxLength={255} />
        </Form.Item>
        {children}
        <Form.Item name="active" label="Đang hoạt động" valuePropName="checked">
          <Switch />
        </Form.Item>
      </Form>
    </Modal>
  );
}

export function BranchModal({ branch, ...props }) {
  return (
    <EditModal {...props} title={branch.branchId ? `Sửa ${branch.name}` : "Thêm cửa hàng"} initial={branch}
      codeMax={20} codeExample="CH02"
      save={(values) => (branch.branchId ? branchService.update(branch.branchId, values) : branchService.create(values))}>
      <Form.Item name="phone" label="Số điện thoại" rules={[{ pattern: /^(\d{10,11})?$/, message: "Số điện thoại phải có 10-11 chữ số" }]}>
        <Input maxLength={11} />
      </Form.Item>
      {!branch.branchId && <p className="text-muted">Cửa hàng mới có sẵn một kho riêng.</p>}
    </EditModal>
  );
}

export function WarehouseModal({ warehouse, branches, ...props }) {
  // Người không có quyền quản lý cửa hàng vẫn thấy cửa hàng hiện tại của kho
  const options = branches.filter((b) => b.active || b.branchId === warehouse.branchId)
    .map((b) => ({ value: b.branchId, label: b.name }));
  if (warehouse.branchId && !options.some((o) => o.value === warehouse.branchId)) {
    options.push({ value: warehouse.branchId, label: warehouse.branchName });
  }
  return (
    <EditModal {...props} title={warehouse.warehouseId ? `Sửa ${warehouse.name}` : "Thêm kho"} initial={warehouse}
      codeMax={30} codeExample="KHO-TONG"
      save={(values) => {
        const data = { ...values, branchId: values.branchId ?? null };
        return warehouse.warehouseId ? inventoryService.updateWarehouse(warehouse.warehouseId, data) : inventoryService.createWarehouse(data);
      }}>
      <Form.Item name="branchId" label="Thuộc cửa hàng" extra="Bỏ trống nếu là kho tổng.">
        <Select allowClear options={options} placeholder="Kho tổng" />
      </Form.Item>
    </EditModal>
  );
}

/** Chọn nhân viên của một cửa hàng. */
export function StaffModal({ branch, onClose, onSaved }) {
  const [candidates, setCandidates] = useState(null);
  const [selected, setSelected] = useState(branch.staff.map((s) => s.userId));
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let stale = false;
    branchService.getStaffCandidates()
      .then((res) => !stale && setCandidates(res.data))
      .catch((err) => !stale && notification.error({ message: "Không tải được nhân viên", description: errorMessage(err) }));
    return () => {
      stale = true;
    };
  }, []);

  const handleSave = () => {
    setSaving(true);
    branchService.setStaff(branch.branchId, selected)
      .then(() => {
        notification.success({ message: "Đã lưu nhân viên" });
        onSaved();
      })
      .catch((err) => {
        notification.error({ message: "Không lưu được nhân viên", description: errorMessage(err) });
        setSaving(false);
      });
  };

  const people = new Map([...branch.staff, ...(candidates || [])].map((s) => [s.userId, s]));

  return (
    <Modal open title={`Nhân viên ${branch.name}`} okText="Lưu" cancelText="Huỷ" onOk={handleSave} onCancel={onClose}
      confirmLoading={saving} okButtonProps={{ disabled: !candidates }}>
      {!candidates ? <Spin /> : (
        <>
          <Select mode="multiple" style={{ width: "100%" }} value={selected} onChange={setSelected}
            optionFilterProp="label" placeholder="Chọn nhân viên" aria-label="Nhân viên"
            options={[...people.values()].map((s) => ({ value: s.userId, label: `${staffName(s)} (${s.email})` }))} />
          <p className="text-muted mt-2">Chỉ hiện tài khoản có vai trò nội bộ. Gán vai trò ở trang Người dùng.</p>
        </>
      )}
    </Modal>
  );
}

export const staffName = (s) => [s.firstName, s.lastName].filter(Boolean).join(" ") || `Người dùng #${s.userId}`;
