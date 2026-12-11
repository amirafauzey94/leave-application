package com.leaveapp.service.leave;

import com.leaveapp.dto.response.ManagerSummary;
import com.leaveapp.enums.LeaveStatus;
import com.leaveapp.repository.LeaveRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Service
public class ManagerSummaryService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final Clock clock;

    public ManagerSummaryService(LeaveRequestRepository leaveRequestRepository, Clock clock) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ManagerSummary getStaffLeaveSummary(Long managerId) {
        LocalDate today = LocalDate.now(clock);
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());

        long pending = leaveRequestRepository.countForManager(managerId, LeaveStatus.PENDING);
        long approvedThisMonth = leaveRequestRepository.countStaffOnLeave(
                managerId, LeaveStatus.APPROVED, monthStart, monthEnd);
        long onLeaveToday = leaveRequestRepository.countStaffOnLeave(
                managerId, LeaveStatus.APPROVED, today, today);

        return new ManagerSummary(pending, approvedThisMonth, onLeaveToday);
    }
}
