package com.n3.mebe.user.event;

import com.n3.mebe.user.entity.UserRole;

/**
 * Module user phát event này khi có thay đổi ảnh hưởng tới quyền của user. Module user không biết
 * ai nghe (hiện tại là iam: gán role mặc định, đồng bộ role, xoá cache quyền).
 *
 * <p>CREDENTIALS_CHANGED: sắp đổi email hoặc mật khẩu (có một trong hai là chiếm được tài khoản).
 *
 * @param legacyRole giá trị cột [user].[role] sau thay đổi (dùng cho CREATED, ROLE_CHANGED)
 */
public record UserAccessChangedEvent(int userId, Change change, UserRole legacyRole) {

    public enum Change { CREATED, ROLE_CHANGED, STATUS_CHANGED, DELETED, CREDENTIALS_CHANGED }
}
