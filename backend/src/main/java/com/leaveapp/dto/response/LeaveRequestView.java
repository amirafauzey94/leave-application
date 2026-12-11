package com.leaveapp.dto.response;

import com.leaveapp.entity.Employee;
import com.leaveapp.entity.LeaveRequest;
import com.leaveapp.enums.DayPart;
import com.leaveapp.enums.LeaveStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record LeaveRequestView(
        Long id,
        String employeeNo,
        String employeeName,
        String managerName,
        String leaveType,
        LocalDate startDate,
        LocalDate endDate,
        DayPart dayPart,
        BigDecimal days,
        String reason,
        LeaveStatus status,
        String decidedBy,
        OffsetDateTime decidedAt,
        OffsetDateTime createdAt) {

    // Call this inside a transaction (the relations are LAZY)
    public static LeaveRequestView from(LeaveRequest r) {
        Employee manager = r.getEmployee().getManager();
        return new LeaveRequestView(
                r.getId(),
                r.getEmployee().getEmployeeNo(),
                r.getEmployee().getName(),
                manager == null ? null : manager.getName(),
                r.getLeaveType().getCode(),
                r.getStartDate(),
                r.getEndDate(),
                r.getDayPart(),
                r.getDays(),
                r.getReason(),
                r.getStatus(),
                r.getDecidedBy() == null ? null : r.getDecidedBy().getName(),
                r.getDecidedAt(),
                r.getCreatedAt());
    }
}