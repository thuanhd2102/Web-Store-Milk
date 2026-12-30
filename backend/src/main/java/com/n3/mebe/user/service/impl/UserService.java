package com.n3.mebe.user.service.impl;

import com.n3.mebe.user.event.PasswordChangedEvent;
import org.springframework.data.domain.Sort;
import com.n3.mebe.shared.dto.Paging;
import com.n3.mebe.shared.dto.PageResponse;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.storage.service.ICloudinaryService;
import com.n3.mebe.user.dto.request.UserUpdateForAdminRequest;
import com.n3.mebe.user.dto.request.UserUpdateRequest;
import com.n3.mebe.user.dto.response.UserResponse;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.event.UserAccessChangedEvent;
import com.n3.mebe.user.mapper.UserMapper;
import com.n3.mebe.user.repository.IUserRepository;
import com.n3.mebe.user.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.springframework.util.StringUtils.hasText;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService implements IUserService {

    private final IUserRepository userRepository;

    private final ICloudinaryService cloudinaryService;

    private final PasswordEncoder passwordEncoder;

    private final UserMapper userMapper;

    private final ApplicationEventPublisher eventPublisher;

    // ---------- đọc ----------

    @Override
    public User getUserById(int id) {
        return userRepository.findById(id).orElseThrow(() -> new AppException(ErrorCode.NO_USER_EXIST));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return Optional.ofNullable(userRepository.findByUsername(username));
    }

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    @Override
    public PageResponse<UserResponse> getUsersPage(String q, UserRole role, int page, int size) {
        return PageResponse.of(userRepository.search(q.trim(), role, Paging.of(page, size, Sort.by(Sort.Direction.DESC, "userId")))
                .map(userMapper::toUserResponse));
    }

    @Override
    public List<UserResponse> getAllUser() {
        return userRepository.findAll().stream().map(userMapper::toUserResponse).toList();
    }

    @Override
    public UserResponse getUserByIdResponse(int id) {
        return userMapper.toUserResponse(getUserById(id));
    }

    @Override
    public UserResponse getUserByEmailResponse(String email) {
        return Optional.ofNullable(userRepository.findByEmail(email)).map(userMapper::toUserResponse)
                .orElseThrow(() -> new AppException(ErrorCode.EMAIL_NO_EXIST));
    }

    @Override
    public UserResponse getUserByUserNameResponse(String username) {
        return findByUsername(username).map(userMapper::toUserResponse)
                .orElseThrow(() -> new AppException(ErrorCode.NO_USER_EXIST));
    }

    @Override
    public List<UserResponse> searchUserByNameForAdmin(String name) {
        return userRepository.findByName(name).stream().map(userMapper::toUserResponse).toList();
    }

    // ---------- sửa ----------

    @Override
    @Transactional
    public boolean updateUserById(int id, UserUpdateRequest request) {
        User user = getUserById(id);
        String email = emailAfterUpdate(user, request.getEmail());
        requireUnique(user, email, request.getPhoneNumber());
        requireCanChangeCredentials(user, email, null);

        user.setAvatar(request.getAvatar());
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(email);
        user.setBirthOfDate(request.getBirthOfDate());
        user.setPhoneNumber(request.getPhoneNumber());
        save(user);
        return true;
    }

    @Override
    @Transactional
    public boolean setAvatar(int id, MultipartFile file) {
        User user = getUserById(id);
        user.setAvatar(cloudinaryService.saveFileToFolder(file, "Avatar User"));
        save(user);
        return true;
    }

    @Override
    @Transactional
    public boolean updateUserByIdForAdmin(int id, UserUpdateForAdminRequest request) {
        User user = getUserById(id);
        String email = emailAfterUpdate(user, request.getEmail());
        requireUnique(user, email, request.getPhoneNumber());
        requireCanChangeCredentials(user, email, request.getPassword());

        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(email);
        user.setBirthOfDate(request.getBirthOfDate());
        user.setPhoneNumber(request.getPhoneNumber());
        user.setPoint(request.getPoint());
        if (hasText(request.getPassword())) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            eventPublisher.publishEvent(new PasswordChangedEvent(id));
        }
        boolean roleChanged = request.getRole() != null && request.getRole() != user.getRole();
        if (roleChanged) {
            user.setRole(request.getRole());
        }
        save(user);
        if (roleChanged) {
            publishAccessChanged(id, UserAccessChangedEvent.Change.ROLE_CHANGED, user.getRole());
        }
        return true;
    }

    /** Quyền kiểm tra ở controller; iam đồng bộ bảng iam_user_role qua event (lỗi thì rollback cả 2). */
    @Override
    @Transactional
    public boolean updateRoleForAdmin(int id, UserRole role) {
        User user = getUserById(id);
        user.setRole(role);
        save(user);
        publishAccessChanged(id, UserAccessChangedEvent.Change.ROLE_CHANGED, role);
        return true;
    }

    @Override
    @Transactional
    public boolean setStatusUserForAdmin(int id, UserStatus status) {
        User user = getUserById(id);
        if (user.getRole() == UserRole.ADMIN) {
            return false;
        }
        user.setStatus(status);
        save(user);
        publishAccessChanged(id, UserAccessChangedEvent.Change.STATUS_CHANGED, user.getRole());
        return true;
    }

    @Override
    @Transactional
    public void deleteUserById(int id) {
        // Báo trước khi xoá: iam còn đọc được role của user để chặn xoá super admin cuối cùng.
        publishAccessChanged(id, UserAccessChangedEvent.Change.DELETED, null);
        userRepository.deleteById(id);
    }

    private void save(User user) {
        user.setUpdateAt(Instant.now());
        userRepository.save(user);
    }

    /** Bỏ trống email khi sửa = giữ email cũ. */
    private static String emailAfterUpdate(User user, String email) {
        return hasText(email) ? email : user.getEmail();
    }

    /** Email, số điện thoại mới không được trùng với người khác. */
    private void requireUnique(User user, String email, String phone) {
        if (hasText(email) && !email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmail(email)) {
            throw new AppException(ErrorCode.EMAIL_EXIST);
        }
        if (hasText(phone) && !phone.equals(user.getPhoneNumber()) && userRepository.existsByPhoneNumber(phone)) {
            throw new AppException(ErrorCode.PHONE_NUMBER_EXIST);
        }
    }

    /** Có đổi email hoặc mật khẩu thì hỏi iam trước; không được phép thì listener ném lỗi. */
    private void requireCanChangeCredentials(User user, String newEmail, String newPassword) {
        if (hasText(newPassword) || !Objects.equals(newEmail, user.getEmail())) {
            publishAccessChanged(user.getUserId(), UserAccessChangedEvent.Change.CREDENTIALS_CHANGED, null);
        }
    }

    /** Báo cho module khác (iam) biết quyền của user có thể đã đổi. Listener chạy cùng transaction. */
    private void publishAccessChanged(int userId, UserAccessChangedEvent.Change change, UserRole legacyRole) {
        eventPublisher.publishEvent(new UserAccessChangedEvent(userId, change, legacyRole));
    }
}
