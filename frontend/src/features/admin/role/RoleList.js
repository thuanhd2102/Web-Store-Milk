import React, { useCallback, useEffect, useState } from "react";
import { Button, Popconfirm, Space, Table, Tag, notification } from "antd";
import { iamService } from "../../../shared/api/iamService";
import { useAccess } from "../../../shared/utils/access";
import { errorMessage } from "../../../shared/utils/errorMessage";
import RoleEditor from "./RoleEditor";

export default function RoleList() {
  const { can, covers, reload: reloadAccess } = useAccess();
  const canManage = can("iam:role:manage");
  const [roles, setRoles] = useState([]);
  const [groups, setGroups] = useState([]);
  const [loading, setLoading] = useState(true);
  const [editing, setEditing] = useState(null); // null: đóng, {}: tạo mới, role: xem/sửa

  const load = useCallback(() => {
    setLoading(true);
    return Promise.all([iamService.getRoles(), iamService.getPermissionGroups()])
      .then(([roleRes, groupRes]) => {
        setRoles(roleRes.data);
        setGroups(groupRes.data);
      })
      .catch((err) => notification.error({ message: "Không tải được vai trò", description: errorMessage(err) }))
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const handleSaved = () => {
    setEditing(null);
    load();
    reloadAccess(); // có thể vừa sửa vai trò của chính mình
  };

  const handleDelete = (role) =>
    iamService.deleteRole(role.roleId)
      .then(() => {
        notification.success({ message: `Đã xoá vai trò ${role.name}` });
        load();
      })
      .catch((err) => notification.error({ message: "Không xoá được vai trò", description: errorMessage(err) }));

  const columns = [
    {
      title: "Vai trò",
      key: "name",
      render: (_, role) => (
        <>
          <div>{role.name} {role.system && <Tag>Hệ thống</Tag>}</div>
          <div className="admin-role_code">{role.code}</div>
        </>
      ),
    },
    { title: "Mô tả", dataIndex: "description" },
    {
      title: "Số quyền",
      key: "permissions",
      render: (_, role) => (role.superAdmin ? "Tất cả" : role.permissions.length),
    },
    { title: "Người dùng", dataIndex: "userCount" },
    {
      title: "Thao tác",
      key: "action",
      render: (_, role) => {
        const editable = canManage && covers(role);
        return (
          <Space>
            <Button size="small" onClick={() => setEditing(role)}>{editable ? "Sửa" : "Xem"}</Button>
            {editable && !role.system && (
              <Popconfirm
                title={`Xoá vai trò ${role.name}?`}
                description={role.userCount > 0
                  ? "Vai trò đang có người dùng, hãy gỡ khỏi họ trước."
                  : "Không khôi phục lại được."}
                okText="Xoá"
                cancelText="Không"
                okButtonProps={{ danger: true, disabled: role.userCount > 0 }}
                onConfirm={() => handleDelete(role)}
              >
                <Button size="small" danger>Xoá</Button>
              </Popconfirm>
            )}
          </Space>
        );
      },
    },
  ];

  return (
    <>
      {canManage && (
        <div className="admin-role_toolbar">
          <Button type="primary" onClick={() => setEditing({})}>Thêm vai trò</Button>
        </div>
      )}
      <Table rowKey="roleId" columns={columns} dataSource={roles} loading={loading}
        pagination={false} scroll={{ x: 700 }} />
      {editing && (
        <RoleEditor role={editing} groups={groups} readOnly={!canManage || (editing.roleId && !covers(editing))}
          onClose={() => setEditing(null)} onSaved={handleSaved} />
      )}
    </>
  );
}
