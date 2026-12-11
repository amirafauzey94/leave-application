package com.leaveapp.dto.response;

import com.leaveapp.enums.Role;

public record UserInfo(
        Long id,
        String employeeNo,
        String name,
        String email,
        String jobTitle,
        Role role) {
}