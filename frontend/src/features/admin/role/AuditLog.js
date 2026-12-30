import React, { useEffect, useState } from "react";
import { Table, notification } from "antd";
import { iamService } from "../../../shared/api/iamService";
import { errorMessage } from "../../../shared/utils/errorMessage";

const PAGE_SIZE = 20;

const ACTION_LABELS = {
  ROLE_CREATE: "Tạo vai trò",
  ROLE_UPDATE: "Sửa vai trò",
  ROLE_DELETE: "Xoá vai trò",
  USER_ROLES_SET: "Gán vai trò",
  USER_ROLE_DEFAULT: "Vai trò mặc định",
  USER_ROLE_LEGACY_SYNC: "Đổi vai trò (API cũ)",
};

const TARGET_LABELS = { ROLE: "Vai trò", USER: "Người dùng" };

const columns = [
  { title: "Thời gian", dataIndex: "createdAt", render: (value) => new Date(value).toLocaleString("vi-VN") },
  { title: "Người thực hiện", dataIndex: "actorUserId", render: (id) => (id ? `Người dùng #${id}` : "Hệ thống") },
  { title: "Thao tác", dataIndex: "action", render: (action) => ACTION_LABELS[action] || action },
  { title: "Đối tượng", key: "target", render: (_, row) => `${TARGET_LABELS[row.targetType] || row.targetType} #${row.targetId}` },
  { title: "Chi tiết", dataIndex: "detail" },
];

export default function AuditLog() {
  const [page, setPage] = useState(1);
  const [data, setData] = useState({ items: [], totalItems: 0 });
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let stale = false;
    setLoading(true);
    iamService.getAudit(page - 1, PAGE_SIZE)
      .then((res) => !stale && setData(res.data))
      .catch((err) => notification.error({ message: "Không tải được nhật ký", description: errorMessage(err) }))
      .finally(() => !stale && setLoading(false));
    return () => {
      stale = true;
    };
  }, [page]);

  return (
    <Table rowKey="auditId" columns={columns} dataSource={data.items} loading={loading} scroll={{ x: 900 }}
      pagination={{ current: page, pageSize: PAGE_SIZE, total: data.totalItems, showSizeChanger: false, onChange: setPage }} />
  );
}
