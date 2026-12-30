package com.n3.mebe.user.service.impl;

import com.n3.mebe.user.event.PasswordChangedEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.util.DataUtils;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.repository.IUserRepository;
import com.n3.mebe.user.service.IPasswordService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class PasswordService implements IPasswordService {

    /** Đánh dấu mật khẩu tạm của user còn hạn. Khoá theo userId, không lưu mật khẩu vào Redis. */
    private static final String TEMPORARY_KEY = "password:reset:";
    private static final Duration TEMPORARY_TTL = Duration.ofMinutes(15);

    private final IUserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final StringRedisTemplate redis;

    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public String changePassword(int userId, String oldPassword, String newPassword) {
        User user = userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.NO_USER_EXIST));
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new AppException(ErrorCode.OLD_PASSWORD_INCORRECT);
        }
        if (user.getStatus() == UserStatus.FORGOT_PASSWORD) {
            // Đang dùng mật khẩu tạm: chỉ đổi được khi nó còn hạn, và chỉ một lần
            if (!Boolean.TRUE.equals(redis.delete(TEMPORARY_KEY + userId))) {
                throw new AppException(ErrorCode.PASSWORD_TIME_OUT);
            }
            user.setStatus(UserStatus.ACTIVE);
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        eventPublisher.publishEvent(new PasswordChangedEvent(userId));
        return "Thay đổi mật khẩu thành công";
    }

    @Override
    @Transactional
    public TemporaryPassword issueTemporary(String email) {
        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new AppException(ErrorCode.EMAIL_NO_EXIST);
        }
        String raw = DataUtils.generateTempPwd(10);
        user.setPassword(passwordEncoder.encode(raw));
        user.setStatus(UserStatus.FORGOT_PASSWORD);
        userRepository.save(user);
        eventPublisher.publishEvent(new PasswordChangedEvent(user.getUserId()));
        redis.opsForValue().set(TEMPORARY_KEY + user.getUserId(), "1", TEMPORARY_TTL);
        return new TemporaryPassword(user, raw);
    }
}
