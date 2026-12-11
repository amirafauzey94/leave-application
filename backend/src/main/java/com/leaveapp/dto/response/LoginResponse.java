package com.leaveapp.dto.response;

import java.time.OffsetDateTime;

public record LoginResponse(
        String token,
        String tokenType,
        OffsetDateTime expiresAt,
        UserInfo user) {
}