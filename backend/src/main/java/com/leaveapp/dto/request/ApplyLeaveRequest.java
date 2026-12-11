package com.leaveapp.dto.request;

import com.leaveapp.enums.DayPart;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ApplyLeaveRequest(
        @NotBlank String leaveTypeCode,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        DayPart dayPart,
        @NotBlank @Size(max = 500) String reason) {
}