package com.n3.mebe.user.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;


import com.n3.mebe.user.dto.request.UserCreateForAdminRequest;
import com.n3.mebe.user.dto.request.UserCreateRequest;
import com.n3.mebe.user.dto.request.UserUpdateForAdminRequest;
import com.n3.mebe.user.dto.request.UserUpdateRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.user.dto.response.GuestResponse;
import com.n3.mebe.user.dto.response.UserResponse;
import com.n3.mebe.user.dto.response.UserForTrackingResponse;

import com.n3.mebe.notification.service.ISendMailService;

import com.n3.mebe.auth.service.impl.OtpService;
import com.n3.mebe.shared.web.RateLimit;
import com.n3.mebe.user.service.IUserService;
import com.n3.mebe.shared.validation.Rules;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final IUserService userService;

    private final ISendMailService sendMailService;

    private final OtpService otpService;



    /**
     *  Request from Client
     *
     */

    //sign up user
    //Đăng ký thành công gửi Email thông báo
    @RateLimit(name = "signup", max = 10, windowSeconds = 600)
    @PostMapping("/signup")
    public ResponseEntity<ResponseData> createUser(@Valid @RequestBody UserCreateRequest request) {
        boolean check = userService.createUser(request);
        ResponseData responseData = new ResponseData();
        if (check) {
            try {
                sendMailService.sendMailCreateSuccess(request.getEmail());
            } catch (RuntimeException e) {
                // Tài khoản đã tạo xong: lỗi mail không được báo thành đăng ký thất bại
                log.error("Không gửi được mail chào mừng", e);
            }
            responseData.setDescription("Đăng ký thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Đăng ký thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }


    @PreAuthorize("hasAuthority('user:create') and (#request.role == null or #request.role.name() != 'ADMIN' or hasRole('SUPER_ADMIN'))")
    @PostMapping("/admin/signup")
    public ResponseEntity<ResponseData> createUserForAdmin(@Valid @RequestBody UserCreateForAdminRequest request) {
        boolean check = userService.createUserForAdmin(request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Đăng ký thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Đăng ký thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @RateLimit(name = "otp-send", max = 5, windowSeconds = 600)
    @PostMapping("/send_otp_mail")
    public ResponseEntity<ResponseData> sendOtpEmailExist(
            @RequestParam @NotBlank(message = Rules.EMAIL_REQUIRED) @Email(message = Rules.EMAIL_MSG) String email) {
        boolean check = sendMailService.sendOtpCheckEmailExist(email);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Gửi mã xác minh thành công!");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Bạn chưa từng mua hàng!");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    // API to check OTP
    @RateLimit(name = "otp-check", max = 20)
    @PostMapping("/check_otp")
    public ResponseEntity<String> checkOtp(@RequestParam String email, @RequestParam String otp) {
        otpService.verify(email, otp);
        return ResponseEntity.ok("Xác minh thành công");
    }

    //Update guest to user
    @RateLimit(name = "signup", max = 10, windowSeconds = 600)
    @PostMapping("/signup_guest")
    public ResponseEntity<ResponseData> updateGuestToUser(@Valid @RequestBody UserCreateRequest request) {
        boolean check = userService.updateGuestToUser(request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Đăng ký thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Đăng ký thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }


    //Update user by id
    @PreAuthorize("@access.isSelfOr(#user_id, 'user:update:all')")
    @PutMapping("/update/{user_id}")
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
    @PutMapping(value = "/update_avatar/{user_id}" , consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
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
    @PutMapping("/update_admin/uId={user_id}")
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
    @PutMapping("/update_role/uId={user_id}")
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
    @PutMapping("/change_password/uId={user_id}")
    public String changePasswordUser(@PathVariable("user_id") int user_id,
                                     @RequestParam String passwordOld,
                                     @RequestParam @Size(min = Rules.PASSWORD_MIN, max = Rules.PASSWORD_MAX, message = Rules.PASSWORD_MSG) String passwordNew) {
        return userService.changePassword(user_id, passwordOld, passwordNew);
    }

    @PreAuthorize("hasAuthority('user:ban')")
    @PutMapping("/set_status/uId={user_id}")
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
    @DeleteMapping("/delete/{user_id}")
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
    @GetMapping("/list")
    public List<UserResponse> getUserList() {
        return userService.getAllUser();
    }

    //Response a user by id
    @PreAuthorize("@access.isSelfOr(#user_id, 'user:read:all')")
    @GetMapping("/{user_id}")
    public UserResponse getUser(@PathVariable("user_id") int user_id) {

        return userService.getUserByIdResponse(user_id);
    }

    @PreAuthorize("@access.isSelfUsernameOr(#user_name, 'user:read:all')")
    @GetMapping("/username={user_name}")
    public UserResponse getUserByUserName(@PathVariable("user_name") String user_name) {

        return userService.getUserByUserNameResponse(user_name);
    }

    // check email lấy ra user bằng email
    //nếu email không có trên hệ thống thông báo email không tồn tại
    @PreAuthorize("hasAuthority('user:read:all')")
    @GetMapping("/check_email")
    public UserResponse getUserByEmail(@RequestParam String email) {
        return userService.getUserByEmailResponse(email);
    }


    // Lấy ra guest từng đặt hàng bằng email có trong order. Công khai, nhưng email phải vừa xác minh bằng OTP
    @GetMapping("/check_email_guest")
    public GuestResponse getGuestByEmail(@RequestParam String email) {
        return userService.getGuestByEmailResponse(email);
    }

    @PreAuthorize("@access.isSelfOr(#userId, 'user:read:all')")
    @GetMapping("/tracking/{userId}")
    public UserForTrackingResponse getUserForTrackingResponse(@PathVariable("userId") int userId) {
        return userService.getUserTrackingByIdResponse(userId);
    }


    @PreAuthorize("hasAuthority('user:read:all')")
    @GetMapping("/search_name")
    public List<UserResponse> searchByNameForAdmin(@RequestParam String name) {
        return userService.searchUserByNameForAdmin(name);
    }

}
