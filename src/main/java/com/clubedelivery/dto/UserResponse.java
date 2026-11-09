package com.clubedelivery.dto;

import com.clubedelivery.model.Role;
import com.clubedelivery.model.User;

public record UserResponse(Long id, String name, String email, String phone, Role role) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getRole());
    }
}
