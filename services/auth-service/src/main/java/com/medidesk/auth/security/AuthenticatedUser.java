package com.medidesk.auth.security;

import com.medidesk.common.enums.Role;

public record AuthenticatedUser(
        Long userId,
        String email,
        Role role
) {
}
