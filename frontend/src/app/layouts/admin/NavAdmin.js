import { NavLink, useLocation } from "react-router-dom";
import "./NavAdmin.css";
import logo from "../../../shared/images/Logo_Header_RemoveBackground.png";
import { hasAnyPermission, useAccess } from "../../../shared/utils/access";
import { visibleMenu } from "./adminMenu";

export default function NavAdmin() {
  const { access } = useAccess();
  const { pathname } = useLocation();

  const isActive = (item) => (item.exact ? pathname === item.to : pathname.startsWith(item.to));

  return (
    <div id="wrapper-navbar">
      <div className="sidebar-brand-text mx-3">
        <img src={logo} alt="MeBe" height="50" />
      </div>

      <ul className="navbar-nav  sidebar sidebar-dark accordion" id="accordionSidebar">
        {visibleMenu(access).map((item) => {
          const children = (item.children || []).filter((child) => hasAnyPermission(access, child.anyOf));
          return (
            <li key={item.to} className={`nav-item ${isActive(item) ? "active" : ""}`}>
              <NavLink className="nav-link" to={item.to} end={item.exact}>
                <i className={`fa-solid ${item.icon}`}></i>
                <span>{item.label}</span>
              </NavLink>
              {isActive(item) && children.length > 0 && (
                <div className="collapse show">
                  <div className="bg-white py-2 collapse-inner rounded">
                    {children.map((child) => (
                      <NavLink key={child.to} to={child.to} className="collapse-item">{child.label}</NavLink>
                    ))}
                  </div>
                </div>
              )}
            </li>
          );
        })}
      </ul>
    </div>
  );
}
