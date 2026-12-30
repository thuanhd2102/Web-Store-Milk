package com.n3.mebe.user.service;

import com.n3.mebe.user.dto.request.UserCreateForAdminRequest;
import com.n3.mebe.user.dto.request.UserCreateRequest;
import com.n3.mebe.user.entity.User;

/** Nơi duy nhất tạo tài khoản. */
public interface IUserAccountService {

    /** Khách tự đăng ký: luôn là member. */
    User register(UserCreateRequest request);

    /** Admin tạo hộ: chọn được role, điểm, trạng thái. */
    User createByAdmin(UserCreateForAdminRequest request);
}
