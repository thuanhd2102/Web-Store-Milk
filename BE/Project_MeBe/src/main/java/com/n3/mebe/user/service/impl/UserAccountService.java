package com.n3.mebe.user.service.impl;

import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.dto.request.UserCreateForAdminRequest;
import com.n3.mebe.user.dto.request.UserCreateRequest;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.event.UserAccessChangedEvent;
import com.n3.mebe.user.repository.IUserRepository;
import com.n3.mebe.user.service.IUserAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class UserAccountService implements IUserAccountService {

    private static final String DEFAULT_AVATAR =
            "https://i.pinimg.com/564x/ed/da/65/edda65c3e3f12f2c75500c4296d3fced.jpg";

    private final IUserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public User register(UserCreateRequest request) {
        User user = new User();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());
        user.setUsername(request.getUsername());
        user.setPhoneNumber(request.getPhoneNumber());
        user.setBirthOfDate(request.getBirthOfDate());
        user.setRole(UserRole.MEMBER);
        user.setStatus(UserStatus.ACTIVE);
        return create(user, request.getPassword());
    }

    @Override
    @Transactional
    public User createByAdmin(UserCreateForAdminRequest request) {
        User user = new User();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());
        user.setUsername(request.getUsername());
        user.setPhoneNumber(request.getPhoneNumber());
        user.setBirthOfDate(request.getBirthOfDate());
        user.setPoint(request.getPoint());
        user.setRole(request.getRole() != null ? request.getRole() : UserRole.MEMBER);
        user.setStatus(request.getStatus() != null ? request.getStatus() : UserStatus.ACTIVE);
        return create(user, request.getPassword());
    }

    private User create(User user, String rawPassword) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new AppException(ErrorCode.EMAIL_EXIST);
        }
        if (userRepository.existsByUsername(user.getUsername())) {
            throw new AppException(ErrorCode.USERNAME_EXIST);
        }
        if (userRepository.existsByPhoneNumber(user.getPhoneNumber())) {
            throw new AppException(ErrorCode.PHONE_NUMBER_EXIST);
        }
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setAvatar(DEFAULT_AVATAR);
        Instant now = Instant.now();
        user.setCreateAt(now);
        user.setUpdateAt(now);
        userRepository.save(user);
        // iam gán role tương ứng trong cùng transaction: không có tài khoản nào thiếu quyền
        eventPublisher.publishEvent(new UserAccessChangedEvent(user.getUserId(),
                UserAccessChangedEvent.Change.CREATED, user.getRole()));
        return user;
    }
}
