import React from "react";
import { Navigate, useLocation } from "react-router-dom";
import { Button, Result, Spin } from "antd";

import "./css/LayoutAdmin.css";

import NavAdmin from "../components/navbarAdmin/NavAdmin";
import HeaderAdmin from "../components/headerAdmin/HeaderAdmin";
import { firstAdminPath } from "../components/navbarAdmin/adminMenu";
import { AccessProvider, hasAnyPermission, useAccess } from "../service/access";
import { errorMessage } from "../service/errorMessage";
import { localService } from "../service/localService";

/** Chỉ hiện trang khi người dùng có ít nhất một quyền trong anyOf. */
function AdminContent({ anyOf, Component }) {
  const { access, error, reload } = useAccess();
  const { pathname } = useLocation();

  if (!access) {
    return error
      ? <Result status="error" title="Không tải được quyền của bạn" subTitle={errorMessage(error)}
          extra={<Button onClick={reload}>Thử lại</Button>} />
      : <div className="text-center p-5"><Spin size="large" /></div>;
  }
  if (hasAnyPermission(access, anyOf)) return <Component />;

  // Không xem được trang tổng quan thì vào trang đầu tiên được phép
  const firstPath = firstAdminPath(access);
  if (pathname === "/admin" && firstPath) return <Navigate to={firstPath} replace />;
  return (
    <Result status="403" title="Bạn không có quyền vào trang này"
      subTitle="Liên hệ quản trị viên nếu bạn cần dùng trang này."
      extra={<Button type="primary" href="/">Về trang chủ</Button>} />
  );
}

export default function LayoutAdmin({ Component, anyOf }) {
  if (!localService.getToken()) return <Navigate to="/signin" replace />;

  return (
    <AccessProvider>
      <div className="container-admin">
        <div className="bg-gradient-primary">
          <NavAdmin />
        </div>
        <div className="admin-content">
          <HeaderAdmin />
          <AdminContent anyOf={anyOf} Component={Component} />
        </div>
      </div>
    </AccessProvider>
  );
}
