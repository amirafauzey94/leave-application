package com.leaveapp.dto.response;

public record CarryForwardSummary(
        int fromYear,
        int toYear,
        int employeesProcessed) {
}