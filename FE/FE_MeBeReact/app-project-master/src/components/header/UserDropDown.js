import { Dropdown, Space } from 'antd';
import './UserDropDown.css'
import { useEffect, useState } from 'react';
import { NavLink } from 'react-router-dom';
import { iamService } from '../../service/iamService';
import { firstAdminPath } from '../navbarAdmin/adminMenu';

const UserDropdown = ({ user, logoutBtn }) => {
  const [adminPath, setAdminPath] = useState(null);

  // Hiện mục quản trị theo quyền, nên vai trò tự tạo cũng vào được
  useEffect(() => {
    if (!user?.id) return;
    iamService.getMyPermissions()
      .then((res) => setAdminPath(firstAdminPath(res.data)))
      .catch(() => setAdminPath(null));
  }, [user?.id]);

  const menuItems = [
    {
      label: logoutBtn,
      key: "1",
    },
    {
      label: <NavLink to={"/account/profile"}>Tài khoản của tôi</NavLink>,
      key: "2",
    },
    {
      label: <NavLink to={"/account/tracking"}>Đơn mua</NavLink>,
      key: "3",
    },
  ];

  if (adminPath) {
    menuItems.push({
      label: <NavLink to={adminPath}>Trang quản trị</NavLink>,
      key: "4",
    });
  }



  return (
    <Dropdown
      menu={{
        items: menuItems,
      }}
      trigger={['click']}
    >
      <a onClick={(e) => e.preventDefault()}>
        <Space>
          <img src={user.avatar} className='avt rounded-circle ' />
        </Space>
      </a>
    </Dropdown>
  )
}


export default UserDropdown;