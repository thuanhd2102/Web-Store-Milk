package com.n3.mebe.user.dto.response;

import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;


import jakarta.persistence.Column;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;



@Data
public class UserResponse {

    private int id;
    private String avatar;
    private String firstName;
    private String lastName;
    private String username;
    private String email;
    private UserRole role;
    private LocalDate birthOfDate;
    private String phoneNumber;
    private int point;
    private UserStatus status;

    private Instant createAt;
    private Instant updateAt;
    private Instant deleteAt;
    private List<UserAddressResponse> listAddress;

}
