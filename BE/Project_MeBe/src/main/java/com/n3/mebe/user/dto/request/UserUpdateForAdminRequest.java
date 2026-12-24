package com.n3.mebe.user.dto.request;

import com.n3.mebe.user.entity.UserRole;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;


@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserUpdateForAdminRequest {

    private String firstName;
    private String lastName;
    private String email;
    /** Mật khẩu mới. Bỏ trống = giữ mật khẩu cũ. */
    private String password;
    @JsonFormat(pattern = "dd/MM/yyyy") //format date
    private Date birthOfDate;
    private String phoneNumber;
    private UserRole role;
    private int point;


}
