package com.n3.mebe.order.dto.request;

import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;


//Day la class cho Guess
@Data
public class OrderUserCreateRequest {

    @NotBlank(message = "INVALID_GUEST_INFO")
    @Size(max = 50, message = "INVALID_GUEST_INFO")
    private String firstName;
    @NotBlank(message = "INVALID_GUEST_INFO")
    @Size(max = 50, message = "INVALID_GUEST_INFO")
    private String lastName;
    @NotBlank(message = "INVALID_GUEST_INFO")
    @Email(message = "INVALID_GUEST_INFO")
    @Size(max = 100, message = "INVALID_GUEST_INFO")
    private String email;
    @NotBlank(message = "INVALID_GUEST_INFO")
    @Pattern(regexp = "\\d{10,11}", message = "INVALID_GUEST_INFO")
    private String phoneNumber;
    //địa chỉ của guess
    private String address;

}
