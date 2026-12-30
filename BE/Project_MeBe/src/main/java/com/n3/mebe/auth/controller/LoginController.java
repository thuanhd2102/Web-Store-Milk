package com.n3.mebe.auth.controller;

import com.n3.mebe.auth.dto.LoginResponse;
import com.n3.mebe.auth.service.ILoginService;
import com.n3.mebe.shared.web.RateLimit;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/login")
@RequiredArgsConstructor
public class LoginController {

    private final ILoginService loginService;

    @RateLimit(name = "login", max = 10)
    @PostMapping
    LoginResponse signin(@RequestParam String username, @RequestParam String password) {
        return loginService.login(username, password);
    }
}
