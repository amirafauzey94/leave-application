package com.leaveapp.service.leave;

import com.leaveapp.dto.response.LeaveRequestView;
import com.leaveapp.entity.Employee;
import com.leaveapp.entity.LeaveRequest;
import com.leaveapp.enums.LeaveStatus;
import com.leaveapp.enums.Role;
import com.leaveapp.exception.BusinessException;
import com.leaveapp.exception.ResourceNotFoundException;
import com.leaveapp.repository.EmployeeRepository;
import com.leaveapp.repository.LeaveRequestRepository;
import com.leaveapp.repository.specification.LeaveRequestSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

@Service
public class LeaveApprovalService {

    private final EmployeeRepository employeeRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final Clock clock;

    public LeaveApprovalService(EmployeeRepository employeeRepository,
                                LeaveRequestRepository leaveRequestRepository,
                                Clock clock) {
        this.employeeRepository = employeeRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<LeaveRequestView> getStaffLeaveRequests(Long managerId, LeaveStatus status,
                                                        String leaveType, String search, Pageable pageable) {
        findActiveManagerOrThrow(managerId);
        Specification<LeaveRequest> spec = LeaveRequestSpecifications.applyLeaveFilters(
                LeaveRequestSpecifications.byDirectManager(managerId), status, leaveType, search, true);
        return leaveRequestRepository.findAll(spec, pageable).map(LeaveRequestView::from);
    }

    @Transactional
    public LeaveRequestView approveLeaveRequest(Long managerId, Long requestId) {
        return approveOrRejectLeaveRequest(managerId, requestId, LeaveStatus.APPROVED);
    }

    @Transactional
    public LeaveRequestView rejectLeaveRequest(Long managerId, Long requestId) {
        return approveOrRejectLeaveRequest(managerId, requestId, LeaveStatus.REJECTED);
    }

    private LeaveRequestView approveOrRejectLeaveRequest(Long managerId, Long requestId, LeaveStatus decision) {
        Employee manager = findActiveManagerOrThrow(managerId);

        LeaveRequest request = leaveRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found"));

        Employee requesterManager = request.getEmployee().getManager();
        if (requesterManager == null || !requesterManager.getId().equals(managerId)) {
            throw new AccessDeniedException("You can only approve or reject requests from your direct reports");
        }

        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new BusinessException("Only Pending requests can be approved or rejected");
        }

        request.setStatus(decision);
        request.setDecidedBy(manager);
        request.setDecidedAt(OffsetDateTime.now(clock));
        return LeaveRequestView.from(request);
    }

    private Employee findActiveManagerOrThrow(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        if (!employee.isActive() || employee.getRole() != Role.MANAGER) {
            throw new AccessDeniedException("Only managers can perform this action");
        }
        return employee;
    }
}