import React, { useEffect, useState } from 'react';
import './PopupUpdateUser.css';
import { Modal, notification } from 'antd';
import { meBeSrc } from '../../../../shared/api/meBeSrc';
import { errorMessage, fieldErrors } from '../../../../shared/utils/errorMessage';
import Successful from '../../../../shared/components/popup/Successful';

const PopupUpdateUser = ({ show, handleClose, user_id }) => {
    const [showModal, setShowModal] = useState(false);
    const [errors, setErrors] = useState({}); // Added state for errors

    /**
     * Call API to get a user by id
     */
    const [user, setUser] = useState({});
    const [formData, setFormData] = useState({
        firstName: '',
        lastName: '',
        email: '',
        password: '',
        birthOfDate: '',
        phoneNumber: '',
        role: '',
        point: 0,
    });

    useEffect(() => {
        // Nạp lại mỗi lần mở để không giữ mật khẩu gõ dở của lần trước
        if (show && user_id) {
            setErrors({});
            meBeSrc.getUserById(user_id)
                .then((res) => {
                    setUser(res.data);
                    setFormData({
                        firstName: res.data.firstName,
                        lastName: res.data.lastName,
                        email: res.data.email,
                        password: '', // BE không trả mật khẩu; để trống = giữ nguyên
                        birthOfDate: formatDateToInput(res.data.birthOfDate),
                        phoneNumber: res.data.phoneNumber,
                        role: res.data.role,
                        point: res.data.point,
                    });
                }).catch((err) => {
                    console.log(err);
                });
        }
    }, [show, user_id]);
    //-----End-----//

    /**
     * Format the date to yyyy-MM-dd for input type="date"
     */
    const formatDateToInput = (date) => {
        const d = new Date(date);
        const month = `0${d.getMonth() + 1}`.slice(-2);
        const day = `0${d.getDate()}`.slice(-2);
        const year = d.getFullYear();
        return `${year}-${month}-${day}`;
    };
    //-----End------//

    /**
     * Format the date to dd/MM/yyyy for backend
     */
    const formatDateToBackend = (date) => {
        const [year, month, day] = date.split('-');
        return `${day}/${month}/${year}`;
    };
    //-----End------//

    /**
     * Handle change input
     * @param {*} e 
     */
    const handleChange = (e) => {
        setFormData({
            ...formData,
            [e.target.id]: e.target.value,
        });
    };
    //-----End-----//

    /**
     * Validate the form data
     */
    const validateForm = () => {
        const today = new Date().toISOString().split('T')[0];
        const newErrors = {};

        if (!/^\d{10,11}$/.test(formData.phoneNumber)) {
            newErrors.phoneNumber = 'Số điện thoại phải từ 10 đến 11 ký tự số';
        }
        if (formData.birthOfDate > today) {
            newErrors.birthOfDate = 'Ngày sinh không được ở tương lai';
        }
        if (formData.point < 0) {
            newErrors.point = 'Điểm không thể âm';
        }
        if (formData.password && formData.password.trim().length < 6) {
            newErrors.password = 'Mật khẩu tối thiểu 6 ký tự';
        }
        setErrors(newErrors);
        return Object.keys(newErrors).length === 0;
    };
    //-----End-----//

    /**
     * Handle form submission
     * @param {*} e 
     */
    const handleSubmit = (e) => {
        e.preventDefault();
        if (!validateForm()) {
            return;
        }
        const updatedFormData = {
            ...formData,
            birthOfDate: formatDateToBackend(formData.birthOfDate)
        };
        meBeSrc.putUserForAdmin(user_id, updatedFormData)
            .then((res) => {
                console.log(res.data);
                setShowModal(true);
                setTimeout(() => {
                    setShowModal(false);
                    handleClose();
                    window.location.reload();
                }, 3000);
            }).catch((err) => {
                setErrors(fieldErrors(err));
                notification.error({ message: 'Không cập nhật được người dùng', description: errorMessage(err) });
            });
    };
    //-----End-----//

    return (
        <Modal visible={show} onCancel={handleClose} footer={null} width={"auto"} centered>
            <Successful show={showModal} onHide={() => setShowModal(false)} message="Cập nhật thông tin thành công!" />
            <div className="admin-user-update">
                <h1>Cập nhật thông tin</h1>
                <form onSubmit={handleSubmit}>
                    <div className="form-group username">
                        <label htmlFor="userName">Tên đăng nhập</label>
                        <input
                            type="text"
                            id="userName"
                            value={user.username}
                            onChange={handleChange}
                            readOnly
                        />
                    </div>

                    <div className='name'>
                        <div className="form-group firstname">
                            <label htmlFor="firstName">Họ</label>
                            <input
                                type="text"
                                id="firstName"
                                value={formData.firstName}
                                onChange={handleChange}
                            />
                        </div>

                        <div className="form-group lastname">
                            <label htmlFor="lastName">Tên</label>
                            <input
                                type="text"
                                id="lastName"
                                value={formData.lastName}
                                onChange={handleChange}
                            />
                        </div>
                    </div>

                    <div className="form-group date">
                        <label htmlFor="birthOfDate">Ngày sinh</label>
                        <input
                            type="date"
                            id="birthOfDate"
                            value={formData.birthOfDate}
                            onChange={handleChange}
                        />
                        {errors.birthOfDate && <p className="error">{errors.birthOfDate}</p>}
                    </div>

                    <div className="form-group email">
                        <label htmlFor="email">Email</label>
                        <input
                            type="email"
                            id="email"
                            value={formData.email}
                            onChange={handleChange}
                        />
                    </div>

                    <div className="form-group phoneNumber">
                        <label htmlFor="phoneNumber">Số điện thoại</label>
                        <input
                            type="text"
                            id="phoneNumber"
                            value={formData.phoneNumber}
                            onChange={handleChange}
                        />
                        {errors.phoneNumber && <p className="error">{errors.phoneNumber}</p>}
                    </div>

                    <div className="form-group password">
                        <label htmlFor="password">Mật khẩu mới</label>
                        <input
                            type="password"
                            id="password"
                            value={formData.password}
                            onChange={handleChange}
                            placeholder="Để trống nếu không đổi"
                            autoComplete="new-password"
                        />
                        {errors.password && <p className="error">{errors.password}</p>}
                    </div>

                    <div className="form-group role_point">
                        <div className="form-group point">
                            <label htmlFor="point">Điểm</label>
                            <input
                                type="number"
                                id="point"
                                value={formData.point}
                                onChange={handleChange}
                            />
                            {errors.point && <p className="error">{errors.point}</p>}
                        </div>
                    </div>

                    <div className="form-group_btn">
                        <button className="btn-close_update" type="button" onClick={handleClose}>Đóng</button>
                        <button className="btn-update" type="submit">Lưu</button>
                    </div>
                </form>
            </div>
        </Modal>
    );
};

export default PopupUpdateUser;
