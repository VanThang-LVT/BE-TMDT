package com.lvt.tmdt.dto.response;

import com.lvt.tmdt.enums.UserStatus;
import lombok.*;
import java.time.LocalDateTime;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {
    private Integer userId;
    private String fullName;
    private String email;
    private String phone;
    private String avatarUrl;
    private UserStatus status;
    private LocalDateTime createdAt;
    private Set<String> roles;
}
