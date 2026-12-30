package com.n3.mebe.order.dto.response;

import com.n3.mebe.user.entity.UserRole;

import com.n3.mebe.user.dto.response.UserAddressResponse;
import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@FieldDefaults(level = AccessLevel.PRIVATE)
public class OrderUserResponse {

    int id;
    String avatar;
    String firstName;
    String lastName;
    String username;
    String email;
    UserRole role;
    LocalDate birthOfDate;
    String phoneNumber;
    int point;
    Instant createAt;
    Instant updateAt;
    Instant deleteAt;

    List<UserAddressResponse> listAddress;
}

