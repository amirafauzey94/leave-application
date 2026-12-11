package com.leaveapp.dto.response;

import java.math.BigDecimal;

public record LeavePreview(
        BigDecimal days,
        BigDecimal remainingAfter,
        boolean unlimited,
        boolean sufficient) {
}