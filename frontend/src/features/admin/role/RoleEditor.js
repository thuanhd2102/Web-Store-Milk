import React, { useState } from "react";
import { Alert, Button, Checkbox, Drawer, Form, Input, Space, notification } from "antd";
import { iamService } from "../../../shared/api/iamService";
import { useAccess } from "../../../shared/utils/access";
import { errorMessage } from "../../../shared/utils/errorMessage";

/** Tạo, sửa hoặc xem một vai trò. Danh sách quyền lấy từ BE nên quyền mới tự hiện ra. */
export default function RoleEditor({ role, groups, readOnly, onClose, onSaved }) {
  const { can } = useAccess();
  const [form] = Form.useForm();
  const isNew = !role.roleId;
  const [selected, setSelected] = useState(() => new Set(role.permissions || []));
  const [saving, setSaving] = useState(false);

  const locked = readOnly || role.superAdmin;

  const toggle = (codes, checked) => {
    setSelected((prev) => {
      const next = new Set(prev);
      codes.forEach((code) => (checked ? next.add(code) : next.delete(code)));
      return next;
    });
  };

  const handleFinish = (values) => {
    const payload = { ...values, description: values.description || "", permissions: [...selected] };
    if (role.superAdmin) delete payload.permissions;
    setSaving(true);
    (isNew
      ? iamService.createRole(payload)
      : iamService.updateRole(role.roleId, { ...payload, version: role.version }))
      .then(() => {
        notification.success({ message: isNew ? "Đã tạo vai trò" : "Đã lưu vai trò" });
        onSaved();
      })
      .catch((err) => {
        notification.error({ message: "Không lưu được vai trò", description: errorMessage(err) });
        setSaving(false);
      });
  };

  const renderGroup = (group) => {
    const codes = group.permissions.map((p) => p.code);
    const grantable = codes.filter(can);
    const count = codes.filter((code) => selected.has(code)).length;
    return (
      <div key={group.module} className="role-editor_group">
        <Checkbox
          checked={count === codes.length}
          indeterminate={count > 0 && count < codes.length}
          disabled={locked || grantable.length === 0}
          onChange={(e) => toggle(grantable, e.target.checked)}
        >
          <strong>{group.moduleName}</strong> ({count}/{codes.length})
        </Checkbox>
        <div className="role-editor_permissions">
          {group.permissions.map((p) => (
            <Checkbox key={p.code} checked={selected.has(p.code)} disabled={locked || !can(p.code)}
              onChange={(e) => toggle([p.code], e.target.checked)}>
              {p.name}
              {p.description && <span className="role-editor_description">{p.description}</span>}
            </Checkbox>
          ))}
        </div>
      </div>
    );
  };

  return (
    <Drawer
      open
      width={Math.min(760, window.innerWidth)}
      title={isNew ? "Thêm vai trò" : role.name}
      onClose={onClose}
      extra={!readOnly && (
        <Space>
          <Button onClick={onClose}>Huỷ</Button>
          <Button type="primary" loading={saving} onClick={() => form.submit()}>Lưu</Button>
        </Space>
      )}
    >
      <Form form={form} layout="vertical" disabled={readOnly} onFinish={handleFinish}
        initialValues={{ code: role.code, name: role.name, description: role.description }}>
        <Form.Item name="name" label="Tên vai trò"
          rules={[{ required: true, whitespace: true, message: "Vui lòng nhập tên vai trò" }]}>
          <Input maxLength={100} placeholder="Nhân viên kho" />
        </Form.Item>
        <Form.Item name="code" label="Mã vai trò" normalize={(value) => value.toUpperCase()}
          extra={role.system ? "Mã của vai trò hệ thống không đổi được." : "Chữ in hoa không dấu, số và dấu gạch dưới."}
          rules={[{ required: true, pattern: /^[A-Z][A-Z0-9_]{1,49}$/, message: "Mã bắt đầu bằng chữ, dài 2-50 ký tự, không dấu, không khoảng trắng" }]}>
          <Input disabled={readOnly || role.system} placeholder="NHAN_VIEN_KHO" />
        </Form.Item>
        <Form.Item name="description" label="Mô tả">
          <Input.TextArea rows={2} maxLength={255} />
        </Form.Item>
      </Form>

      {role.superAdmin
        ? <Alert type="info" message="Vai trò này luôn có mọi quyền, kể cả quyền thêm sau này." />
        : (
          <>
            <h5>Quyền ({selected.size})</h5>
            {groups.map(renderGroup)}
          </>
        )}
    </Drawer>
  );
}
