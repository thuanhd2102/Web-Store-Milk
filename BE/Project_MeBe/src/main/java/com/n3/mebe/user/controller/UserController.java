package com.n3.mebe.user.controller;

import com.n3.mebe.shared.dto.PageResponse;
import org.springframework.security.access.prepost.PreAuthorize;

import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;
import lombok.RequiredArgsConstructor;


import com.n3.mebe.user.dto.request.UserCreateForAdminRequest;
import com.n3.mebe.user.dto.request.UserUpdateForAdminRequest;
import com.n3.mebe.user.dto.request.UserUpdateRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.user.dto.response.UserResponse;


import com.n3.mebe.user.service.IPasswordService;
import com.n3.mebe.user.service.IUserAccountService;
import com.n3.mebe.user.service.IUserService;
import com.n3.mebe.shared.validation.Rules;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class UserController {

    private final IUserService userService;

    private final IUserAccountService accountService;

    private final IPasswordService passwordService;



    /**
     *  Request from Client
     *
     */

    @PreAuthorize("hasAuthority('user:create') and (#request.role == null or #request.role.name() != 'ADMIN' or hasRole('SUPER_ADMIN'))")
    @PostMapping({"/api/v1/users", "/user/admin/signup"})
    public ResponseEntity<ResponseData> createUserForAdmin(@Valid @RequestBody UserCreateForAdminRequest request) {
        accountService.createByAdmin(request);
        ResponseData responseData = new ResponseData();
        responseData.setDescription("Đăng ký thành công");
        responseData.setSuccess(true);
        responseData.setStatus(200);
        return ResponseEntity.ok(responseData);
    }

    //Update user by id
    @PreAuthorize("@access.isSelfOr(#user_id, 'user:update:all')")
    @PutMapping({"/api/v1/users/{user_id}/profile", "/user/update/{user_id}"})
    public String updateUserById(@PathVariable("user_id") int user_id, @Valid @RequestBody UserUpdateRequest request) {
        String msg;
        boolean check = userService.updateUserById(user_id , request);
        if (check){
            msg = "Cập nhập thành công";
        }else {
            msg = "Cập nhập thất bại";
        }
        return msg;
    }

    //Update user by id
    @PreAuthorize("@access.isSelfOr(#user_id, 'user:update:all')")
    @PutMapping(value = {"/api/v1/users/{user_id}/avatar", "/user/update_avatar/{user_id}"} , consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public String setAvatar(@PathVariable("user_id") int user_id, @RequestPart("file") MultipartFile file) {
        String msg;
        boolean check = userService.setAvatar(user_id , file);
        if (check){
            msg = "Cập nhập ảnh đại diện thành công";
        }else {
            msg = "Cập nhập ảnh đại diện thất bại";
        }
        return msg;
    }


    //Update user by id for admin
    @PreAuthorize("hasAuthority('user:update:all') and (#request.role == null or #request.role.name() != 'ADMIN' or hasRole('SUPER_ADMIN'))")
    @PutMapping({"/api/v1/users/{user_id}", "/user/update_admin/uId={user_id}"})
    public String updateUserForAdmin(@PathVariable("user_id") int user_id, @Valid @RequestBody UserUpdateForAdminRequest request) {
        String msg;
        boolean check = userService.updateUserByIdForAdmin(user_id , request);
        if (check){
            msg = "Cập nhập người dùng thành công";
        }else {
            msg = "Cập nhập người dùng thất bại";
        }
        return msg;
    }

    @PreAuthorize("hasAuthority('user:role:assign') and (#role.name() != 'ADMIN' or hasRole('SUPER_ADMIN'))")
    @PutMapping({"/api/v1/users/{user_id}/role", "/user/update_role/uId={user_id}"})
    public String updateRoleForAdmin(@PathVariable("user_id") int user_id, @RequestParam UserRole role) {
        String msg;
        boolean check = userService.updateRoleForAdmin(user_id , role);
        if (check){
            msg = "Cập nhập role thành công";
        }else {
            msg = "Cập nhập role thất bại";
        }
        return msg;
    }

    @PreAuthorize("@access.isSelf(#user_id)")
    @PutMapping({"/api/v1/users/{user_id}/password", "/user/change_password/uId={user_id}"})
    public String changePasswordUser(@PathVariable("user_id") int user_id,
                                     @RequestParam String passwordOld,
                                     @RequestParam @Size(min = Rules.PASSWORD_MIN, max = Rules.PASSWORD_MAX, message = Rules.PASSWORD_MSG) String passwordNew) {
        return passwordService.changePassword(user_id, passwordOld, passwordNew);
    }

    @PreAuthorize("hasAuthority('user:ban')")
    @PutMapping({"/api/v1/users/{user_id}/status", "/user/set_status/uId={user_id}"})
    public String setStatusForAdmin(@PathVariable("user_id") int user_id, @RequestParam UserStatus status) {
        String msg= "";

        boolean check = userService.setStatusUserForAdmin(user_id , status);

        if (status == UserStatus.BANNED) {
            msg = check ? "Khóa tài khoản thành công" : "Khóa tài khoản thất bại";
        } else if (status == UserStatus.ACTIVE) {
            msg = check ? "Mở khóa tài khoản thành công" : "Mở khóa tài khoản thất bại";
        }
        return msg;
    }

    //Delete user by id
    @PreAuthorize("hasAuthority('user:delete')")
    @DeleteMapping({"/api/v1/users/{user_id}", "/user/delete/{user_id}"})
    public String deleteUser(@PathVariable("user_id") int user_id) {
        userService.deleteUserById(user_id);
        return "User have been deleted";
    }

    /**
     *  Response to Client
     *
     */

    //Response list user
    @PreAuthorize("hasAuthority('user:read:all')")
    @GetMapping({"/api/v1/users/all", "/user/list"})
    public List<UserResponse> getUserList() {
        return userService.getAllUser();
    }

    @PreAuthorize("hasAuthority('user:read:all')")
    @GetMapping({"/api/v1/users", "/user/page"})
    public PageResponse<UserResponse> getUsersPage(@RequestParam(defaultValue = "") String q,
                                                   @RequestParam(required = false) UserRole role,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return userService.getUsersPage(q, role, page, size);
    }

    //Response a user by id
    @PreAuthorize("@access.isSelfOr(#user_id, 'user:read:all')")
    @GetMapping({"/api/v1/users/{user_id}", "/user/{user_id}"})
    public UserResponse getUser(@PathVariable("user_id") int user_id) {

        return userService.getUserByIdResponse(user_id);
    }

    @PreAuthorize("@access.isSelfUsernameOr(#user_name, 'user:read:all')")
    @GetMapping({"/api/v1/users/username/{user_name}", "/user/username={user_name}"})
    public UserResponse getUserByUserName(@PathVariable("user_name") String user_name) {

        return userService.getUserByUserNameResponse(user_name);
    }

    // check email lấy ra user bằng email
    //nếu email không có trên hệ thống thông báo email không tồn tại
    @PreAuthorize("hasAuthority('user:read:all')")
    @GetMapping({"/api/v1/users/email", "/user/check_email"})
    public UserResponse getUserByEmail(@RequestParam String email) {
        return userService.getUserByEmailResponse(email);
    }


    @PreAuthorize("hasAuthority('user:read:all')")
    @GetMapping({"/api/v1/users/search", "/user/search_name"})
    public List<UserResponse> searchByNameForAdmin(@RequestParam String name) {
        return userService.searchUserByNameForAdmin(name);
    }

}
