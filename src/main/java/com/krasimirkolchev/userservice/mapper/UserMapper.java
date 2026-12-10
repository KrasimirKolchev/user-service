package com.krasimirkolchev.userservice.mapper;

import com.krasimirkolchev.userservice.dto.UserResponse;
import com.krasimirkolchev.userservice.persistence.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {
    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }

}
