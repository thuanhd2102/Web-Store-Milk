package com.n3.mebe.user.dto.request;

import jakarta.validation.constraints.*;
import com.n3.mebe.shared.validation.Rules;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;


@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserCreateRequest {

    @NotBlank(message = Rules.FIRST_NAME_MSG)
    @Size(max = 50, message = Rules.FIRST_NAME_MSG)
    private String firstName;
    @NotBlank(message = Rules.LAST_NAME_MSG)
    @Size(max = 50, message = Rules.LAST_NAME_MSG)
    private String lastName;
    @NotBlank(message = "Vui lòng nhập tên đăng nhập")
    @Size(max = 50, message = "Tên đăng nhập tối đa 50 ký tự")
    private String username;
    @NotBlank(message = Rules.EMAIL_REQUIRED)
    @Email(message = Rules.EMAIL_MSG)
    @Size(max = 100, message = "Email tối đa 100 ký tự")
    private String email;
    @NotBlank(message = Rules.PASSWORD_MSG)
    @Size(min = Rules.PASSWORD_MIN, max = Rules.PASSWORD_MAX, message = Rules.PASSWORD_MSG)
    private String password;

    @JsonFormat(pattern = "dd/MM/yyyy") //format date
    @PastOrPresent(message = Rules.BIRTH_MSG)
    private LocalDate birthOfDate;
    @NotNull(message = Rules.PHONE_MSG)
    @Pattern(regexp = Rules.PHONE, message = Rules.PHONE_MSG)
    private String phoneNumber;

}
