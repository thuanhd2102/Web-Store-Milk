package com.n3.mebe.user.dto.request;

import jakarta.validation.constraints.*;
import com.n3.mebe.shared.validation.Rules;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;


@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserUpdateRequest {

    @Size(max = 255, message = "Đường dẫn ảnh tối đa 255 ký tự")
    private String avatar;
    @NotBlank(message = Rules.FIRST_NAME_MSG)
    @Size(max = 50, message = Rules.FIRST_NAME_MSG)
    private String firstName;
    @NotBlank(message = Rules.LAST_NAME_MSG)
    @Size(max = 50, message = Rules.LAST_NAME_MSG)
    private String lastName;
    /** Bỏ trống = giữ email cũ. */
    @Email(message = Rules.EMAIL_MSG)
    @Size(max = 100, message = "Email tối đa 100 ký tự")
    private String email;
    @JsonFormat(pattern = "dd/MM/yyyy") //format date
    @PastOrPresent(message = Rules.BIRTH_MSG)
    private LocalDate birthOfDate;
    @Pattern(regexp = Rules.PHONE_OPTIONAL, message = Rules.PHONE_MSG)
    private String phoneNumber;


}
