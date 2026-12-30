package com.n3.mebe.user.service;

import com.n3.mebe.user.dto.request.UserUpdateForAdminRequest;
import com.n3.mebe.user.dto.request.UserUpdateRequest;
import com.n3.mebe.user.dto.response.UserResponse;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

/** Tra cứu và sửa thông tin user. Tạo tài khoản: {@link IUserAccountService}; mật khẩu: {@link IPasswordService}. */
public interface IUserService {

    /** @throws com.n3.mebe.shared.exception.AppException NO_USER_EXIST */
    User getUserById(int id);

    Optional<User> findByUsername(String username);

    boolean existsByEmail(String email);

    List<UserResponse> getAllUser();

    UserResponse getUserByIdResponse(int id);

    UserResponse getUserByEmailResponse(String email);

    UserResponse getUserByUserNameResponse(String username);

    List<UserResponse> searchUserByNameForAdmin(String name);

    boolean updateUserById(int id, UserUpdateRequest request);

    boolean setAvatar(int id, MultipartFile file);

    boolean updateUserByIdForAdmin(int id, UserUpdateForAdminRequest request);

    boolean updateRoleForAdmin(int id, UserRole role);

    boolean setStatusUserForAdmin(int id, UserStatus status);

    void deleteUserById(int id);
}
