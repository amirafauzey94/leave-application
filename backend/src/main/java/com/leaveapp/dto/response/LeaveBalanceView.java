package com.leaveapp.dto.response;

import java.math.BigDecimal;

public record LeaveBalanceView(
        String leaveType,
        int year,
        boolean unlimited,
        BigDecimal totalDays,
        BigDecimal carriedForwardDays,
        BigDecimal usedDays,
        BigDecimal remainingDays) {
}