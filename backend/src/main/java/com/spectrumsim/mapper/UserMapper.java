package com.spectrumsim.mapper;

import com.spectrumsim.dto.UserResponse;
import com.spectrumsim.entity.User;
import org.springframework.stereotype.Component;

/** Converts {@link User} entities to API responses. */
@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }
}
