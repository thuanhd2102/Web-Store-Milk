import React, { useEffect, useState } from "react";
import "./AdminUser.css";
import { meBeSrc } from "../../../service/meBeSrc";
import Pagination from '../../../components/pagination/Pagination';
import PopupAddUser from "./addUser/PopupAddUser";
import PopupUpdateUser from "./updateUser/PopupUpdateUser";
import PopupDetailUser from "./detailUser/PopupDetailUser";
import UserRolesModal from "./userRoles/UserRolesModal";
import { iamService } from "../../../service/iamService";
import { useAccess } from "../../../service/access";
import { errorMessage } from "../../../service/errorMessage";
import { Tag, notification } from "antd";

export default function AdminUser() {
  const [showAddUser, setShowAddUser] = useState(false);
  const [showDetailUser, setShowDetailUser] = useState(false);
  const [showUpdateUser, setShowUpdateUser] = useState(false);
  const [selectedUserId, setSelectedUserId] = useState(null);
  const { can, reload: reloadAccess } = useAccess();
  const canReadRoles = can("iam:role:read");
  const [rolesByUser, setRolesByUser] = useState({});
  const [assigningUser, setAssigningUser] = useState(null);

  /**
   * Get list user from backend
   */
  const [users, setUsers] = useState([]);
  useEffect(() => {
    meBeSrc.getListUser()
      .then((res) => {
        setUsers(res.data);
        console.log(res.data);
      }).catch((err) => {
        console.log(err);
      });
  }, []);
  //------End------//


  /**
   * Search user by name
   */
  const [searchTerm, setSearchTerm] = useState("");

  useEffect(() => {
    if (searchTerm) {
      meBeSrc.getSearchUserByName(searchTerm)
        .then((res) => {
          setUsers(res.data);
          console.log(res.data);
        })
        .catch((err) => {
          console.log("Error fetching users", err);
        });
    } else {
      meBeSrc.getListUser()
        .then((res) => {
          setUsers(res.data);
        })
        .catch((err) => {
          console.log("Error fetching users", err);
        });
    }
  }, [searchTerm]);

  const handleSearchChange = (event) => {
    setSearchTerm(event.target.value);
  };
  //------End------//


  /**
   * Handle change status of user
   * @param {*} userId 
   * @param {*} event 
   */
  const handleStatusChange = (userId, event) => {
    const isChecked = event.target.checked;
    const newStatus = isChecked ? 'ban' : 'active';
    meBeSrc.putUserStatus(userId, newStatus)
      .then((res) => {
        alert(res.data); // Hiển thị thông báo thành công hoặc thất bại
        setUsers(users.map(user =>
          user.id === userId ? { ...user, status: newStatus } : user
        ))
      })
      .catch((err) => {
        notification.error({ message: "Không đổi được trạng thái", description: errorMessage(err) });
      });
  };
  //------End------//


  // Get role of user
  const getRole = (role) => {
    switch (role) {
      case 'admin':
        return "Quản trị viên";
      case 'staff':
        return "Nhân viên";
      case 'member':
        return "Thành viên";
      case 'guest':
        return "Khách vãng lai";
      default:
        return "Unknown";
    }
  };
  //------End------//

  const [currentPage, setCurrentPage] = useState(1);
  const usersPerPage = 10;

  const handlePageChange = (pageNumber) => {
    setCurrentPage(pageNumber);
  };

  const currentUsers = users.slice((currentPage - 1) * usersPerPage, currentPage * usersPerPage);
  const totalPages = Math.ceil(users.length / usersPerPage);

  // Vai trò thật nằm ở module phân quyền, lấy theo từng trang
  const visibleIds = currentUsers.map((user) => user.id).join(",");
  useEffect(() => {
    if (!canReadRoles || !visibleIds) return;
    iamService.getRolesOfUsers(visibleIds)
      .then((res) => setRolesByUser((prev) => ({
        ...prev,
        ...Object.fromEntries(res.data.map((item) => [item.userId, item.roles])),
      })))
      .catch((err) => notification.error({ message: "Không tải được vai trò", description: errorMessage(err) }));
  }, [visibleIds, canReadRoles]);

  const handleRolesSaved = (userId, roles) => {
    setRolesByUser((prev) => ({ ...prev, [userId]: roles }));
    setAssigningUser(null);
    reloadAccess(); // có thể vừa đổi quyền của chính mình
  };

  const renderRoles = (user) => {
    const roles = rolesByUser[user.id];
    if (!roles) return getRole(user.role);
    if (roles.length === 0) return "Chưa có vai trò";
    return roles.map((role) => <Tag key={role.roleId}>{role.name}</Tag>);
  };

  return (
    <div className="admin-user">
      <PopupAddUser show={showAddUser} handleClose={() => setShowAddUser(false)} />
      <PopupUpdateUser show={showUpdateUser} handleClose={() => setShowUpdateUser(false)} user_id={selectedUserId} />
      <PopupDetailUser show={showDetailUser} handleClose={() => setShowDetailUser(false)} user_id={selectedUserId} roles={rolesByUser[selectedUserId]} />

      <UserRolesModal user={assigningUser} onClose={() => setAssigningUser(null)} onSaved={handleRolesSaved} />

      <h1>Quản lý người dùng</h1>

      <div className="admin-user_action">
        {can("user:create") ? (
          <button className="btn-add_user" onClick={() => setShowAddUser(true)}> + Thêm người dùng mới</button>
        ) : <span />}
        <div className="admin-user_search">
          <input type="text" className="admin-user_searchinput" placeholder="Nhập tên người dùng cần tìm" onChange={handleSearchChange} value={searchTerm} />
          <i id="search" className="fa-solid fa-magnifying-glass"></i>
        </div>
      </div>

      <div className="box-user">
        <table className="user-list">
          <thead>
            <tr>
              <th>ID</th>
              <th>Tên người dùng</th>
              <th>Email</th>
              <th>Ngày lập</th>
              <th>Khóa</th>
              <th>Vai trò</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {currentUsers.map((user, index) => (
              <tr key={user.id}>
                <td>{user.id}</td>
                <td>{user.firstName} {user.lastName}</td>
                <td>{user.email}</td>
                <td>{new Date(user.createAt).toLocaleDateString()}</td>
                <td>
                  <div className="container-checkbox">
                    <input
                      type="checkbox"
                      className="checkbox"
                      id={`checkbox-${index}`}
                      checked={user.status !== "active"}
                      disabled={!can("user:ban")}
                      onChange={(event) => handleStatusChange(user.id, event)}
                    />
                    <label className="switch" htmlFor={`checkbox-${index}`}>
                      <span className="slider"></span>
                    </label>
                  </div>
                </td>
                <td>{renderRoles(user)}</td>
                <td>
                  <div className="action">
                    <button className="btn btn-warning btn-sm" onClick={() => { setShowDetailUser(true); setSelectedUserId(user.id) }}>
                      <i className="fa-solid fa-eye"></i>
                    </button>
                    {can("user:update:all") && (
                      <button className="btn btn-success btn-sm" title="Sửa thông tin" onClick={() => { setShowUpdateUser(true); setSelectedUserId(user.id) }}>
                        <i className="fa-solid fa-pen-to-square"></i>
                      </button>
                    )}
                    {canReadRoles && can("iam:user-role:assign") && (
                      <button className="btn btn-primary btn-sm" title="Gán vai trò" aria-label={`Gán vai trò cho ${user.firstName} ${user.lastName}`} onClick={() => setAssigningUser(user)}>
                        <i className="fa-solid fa-user-shield"></i>
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <Pagination
        currentPage={currentPage}
        totalPages={totalPages}
        onPageChange={handlePageChange}
      />
    </div>
  );
}
