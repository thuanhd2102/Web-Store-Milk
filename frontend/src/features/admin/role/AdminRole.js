import React from "react";
import { Tabs } from "antd";
import "./AdminRole.css";
import { useAccess } from "../../../shared/utils/access";
import RoleList from "./RoleList";
import AuditLog from "./AuditLog";

export default function AdminRole() {
  const { can } = useAccess();

  const tabs = [
    can("iam:role:read") && { key: "roles", label: "Vai trò", children: <RoleList /> },
    can("iam:audit:read") && { key: "audit", label: "Nhật ký", children: <AuditLog />, destroyInactiveTabPane: true },
  ].filter(Boolean);

  return (
    <div className="admin-role">
      <h1>Phân quyền</h1>
      <Tabs items={tabs} />
    </div>
  );
}
