package com.n3.mebe.auth.controller;

import com.n3.mebe.shared.validation.Rules;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.notification.service.ISendMailService;
import com.n3.mebe.notification.service.impl.SendMailService;
import com.n3.mebe.shared.web.RateLimit;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/forgot_password")
@RequiredArgsConstructor
public class ForgotPasswordController {
    private final SendMailService sendMailService;

    @RateLimit(name = "forgot-password", max = 5, windowSeconds = 600)
    @PostMapping("/email")
    ResponseEntity<Boolean> createSendEmail(
            @RequestParam @NotBlank(message = Rules.EMAIL_REQUIRED) @Email(message = Rules.EMAIL_MSG) String email) {
        return ResponseEntity.ok(sendMailService.createSendEmailForgot(email));
    }
}
