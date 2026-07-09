package com.lvt.tmdt.service.impl;

import com.lvt.tmdt.dto.response.UserResponse;
import com.lvt.tmdt.entity.User;
import com.lvt.tmdt.enums.UserStatus;
import com.lvt.tmdt.repository.UserRepository;
import com.lvt.tmdt.service.intf.UserService;
import com.lvt.tmdt.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Override
    public Page<UserResponse> getUsers(String keyword, UserStatus status, String role, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        
        Page<User> users = userRepository.findUsersByKeywordStatusAndRole(
                (keyword == null || keyword.trim().isEmpty()) ? null : keyword.trim(), 
                status, 
                (role == null || role.trim().isEmpty()) ? null : role.trim(),
                pageable);

        return users.map(userMapper::toUserResponse);
    }

    @Override
    public UserResponse updateUserStatus(Integer adminId, Integer targetUserId, UserStatus newStatus) {
        if (adminId.equals(targetUserId)) {
            throw new IllegalArgumentException("Không thể tự thay đổi trạng thái của chính mình");
        }
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng"));
                
        user.setStatus(newStatus);
        user = userRepository.save(user);
        
        return userMapper.toUserResponse(user);
    }
}
