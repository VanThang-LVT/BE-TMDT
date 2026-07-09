package com.lvt.tmdt.service.intf;

import com.lvt.tmdt.dto.response.UserResponse;
import com.lvt.tmdt.enums.UserStatus;
import org.springframework.data.domain.Page;

public interface UserService {
    Page<UserResponse> getUsers(String keyword, UserStatus status, String role, int page, int size);
    UserResponse updateUserStatus(Integer adminId, Integer targetUserId, UserStatus newStatus);
}
