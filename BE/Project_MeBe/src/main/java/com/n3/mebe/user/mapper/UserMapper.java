package com.n3.mebe.user.mapper;

import com.n3.mebe.user.dto.response.UserResponse;
import com.n3.mebe.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
// listAddress là LAZY; nhờ hibernate.default_batch_fetch_size, map nhiều user chỉ tốn vài câu IN (...)
public class UserMapper {

    private final AddressMapper addressMapper;

    public UserResponse toUserResponse(User user) {
        UserResponse response = new UserResponse();
        response.setId(user.getUserId());
        response.setAvatar(user.getAvatar());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setUsername(user.getUsername());
        response.setEmail(user.getEmail());
        response.setRole(user.getRole());
        response.setBirthOfDate(user.getBirthOfDate());
        response.setPhoneNumber(user.getPhoneNumber());
        response.setPoint(user.getPoint());
        response.setStatus(user.getStatus());
        response.setCreateAt(user.getCreateAt());
        response.setUpdateAt(user.getUpdateAt());
        response.setDeleteAt(user.getDeleteAt());
        response.setListAddress(addressMapper.toUserAddressResponseList(user.getListAddress()));
        return response;
    }
}
