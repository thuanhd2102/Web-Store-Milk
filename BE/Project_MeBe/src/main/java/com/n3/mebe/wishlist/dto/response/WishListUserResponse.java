package com.n3.mebe.wishlist.dto.response;


import lombok.Data;

import java.time.LocalDate;


@Data
public class WishListUserResponse {

    private int id;
    private String firstName;
    private String lastName;
    private String username;
    private String email;
    private LocalDate birthOfDate;
    private String phoneNumber;
    private int point;


}
