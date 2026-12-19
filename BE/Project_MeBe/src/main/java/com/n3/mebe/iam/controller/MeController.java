package com.n3.mebe.iam.controller;

import com.n3.mebe.iam.dto.MyPermissionsResponse;
import com.n3.mebe.iam.service.IamQueryService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class MeController {

    private final IamQueryService queryService;

    /** Role và quyền của người đang đăng nhập, để FE ẩn/hiện menu và nút. */
    @GetMapping("/permissions")
    @PreAuthorize("isAuthenticated()")
    public MyPermissionsResponse myPermissions() {
        return queryService.me(CurrentUser.get().orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED)));
    }
}
