import React, { useEffect, useState } from "react";
import { Checkbox, Modal, Spin, notification } from "antd";
import { iamService } from "../../../../shared/api/iamService";
import { useAccess } from "../../../../shared/utils/access";
import { errorMessage } from "../../../../shared/utils/errorMessage";

/** Gán vai trò cho một người dùng. Mở khi user khác null. */
export default function UserRolesModal({ user, onClose, onSaved }) {
  const { covers } = useAccess();
  const [roles, setRoles] = useState(null); // null: chưa tải xong
  const [selected, setSelected] = useState([]);
  const [saving, setSaving] = useState(false);
  const userId = user?.id;

  useEffect(() => {
    if (!userId) return undefined;
    let stale = false;
    setRoles(null);
    Promise.all([iamService.getRoles(), iamService.getUserRoles(userId)])
      .then(([roleRes, userRes]) => {
        if (stale) return;
        setSelected(userRes.data.roles.map((role) => role.roleId));
        setRoles(roleRes.data);
      })
      .catch((err) => !stale && notification.error({ message: "Không tải được vai trò", description: errorMessage(err) }));
    return () => {
      stale = true;
    };
  }, [userId]);

  const handleSave = () => {
    setSaving(true);
    iamService.setUserRoles(userId, selected)
      .then((res) => {
        notification.success({ message: "Đã lưu vai trò" });
        onSaved(userId, res.data.roles);
      })
      .catch((err) => notification.error({ message: "Không lưu được vai trò", description: errorMessage(err) }))
      .finally(() => setSaving(false));
  };

  return (
    <Modal open={Boolean(user)} title={user && `Vai trò của ${user.firstName} ${user.lastName}`}
      okText="Lưu" cancelText="Huỷ" onOk={handleSave} onCancel={onClose}
      confirmLoading={saving} okButtonProps={{ disabled: !roles }}>
      {!roles ? <Spin /> : (
        <Checkbox.Group value={selected} onChange={setSelected} style={{ display: "grid", gap: 10 }}>
          {roles.map((role) => (
            <Checkbox key={role.roleId} value={role.roleId} disabled={!covers(role)}>
              {role.name}
              {role.description && <span className="text-muted d-block small">{role.description}</span>}
            </Checkbox>
          ))}
        </Checkbox.Group>
      )}
    </Modal>
  );
}
