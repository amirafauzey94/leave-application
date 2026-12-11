package com.leaveapp.service.leave;

import com.leaveapp.dto.request.ApplyLeaveRequest;
import com.leaveapp.dto.response.LeavePreview;
import com.leaveapp.dto.response.LeaveRequestView;
import com.leaveapp.entity.Employee;
import com.leaveapp.entity.LeaveEntitlement;
import com.leaveapp.entity.LeaveRequest;
import com.leaveapp.entity.LeaveType;
import com.leaveapp.enums.DayPart;
import com.leaveapp.enums.LeaveStatus;
import com.leaveapp.exception.BusinessException;
import com.leaveapp.exception.ResourceNotFoundException;
import com.leaveapp.repository.EmployeeRepository;
import com.leaveapp.repository.LeaveEntitlementRepository;
import com.leaveapp.repository.LeaveRequestRepository;
import com.leaveapp.repository.LeaveTypeRepository;
import com.leaveapp.repository.specification.LeaveRequestSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Service
public class LeaveRequestService {

    private final EmployeeRepository employeeRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveEntitlementRepository entitlementRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final WorkingDayService workingDayService;
    private final LeaveBalanceService leaveBalanceService;
    private final Clock clock;

    public LeaveRequestService(EmployeeRepository employeeRepository,
                               LeaveTypeRepository leaveTypeRepository,
                               LeaveEntitlementRepository entitlementRepository,
                               LeaveRequestRepository leaveRequestRepository,
                               WorkingDayService workingDayService,
                               LeaveBalanceService leaveBalanceService,
                               Clock clock) {
        this.employeeRepository = employeeRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.entitlementRepository = entitlementRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.workingDayService = workingDayService;
        this.leaveBalanceService = leaveBalanceService;
        this.clock = clock;
    }

    @Transactional
    public LeaveRequestView submitLeaveRequest(Long employeeId, ApplyLeaveRequest dto) {
        Employee employee = employeeRepository.findById(employeeId)
                .filter(Employee::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        String typeCode = dto.leaveTypeCode().trim().toUpperCase();
        LeaveType leaveType = leaveTypeRepository.findByCode(typeCode)
                .orElseThrow(() -> new BusinessException("Unknown leave type: " + typeCode));

        DayPart dayPart = (dto.dayPart() == null) ? DayPart.FULL : dto.dayPart();
        LocalDate start = dto.startDate();
        LocalDate end = dto.endDate();

        BigDecimal days = workingDayService.calculateDays(start, end, dayPart);
        if (days.signum() == 0) {
            throw new BusinessException("The request must include at least one working day");
        }

        if (start.isBefore(LocalDate.now(clock))) {
            throw new BusinessException("Start date cannot be in the past");
        }

        long overlaps = leaveRequestRepository.countOverlapping(
                employeeId, LeaveBalanceService.ACTIVE_STATUSES, start, end);
        if (overlaps > 0) {
            throw new BusinessException("This request overlaps with another Pending or Approved request");
        }

        if (leaveType.getDefaultDaysPerYear() != null) {
            validateSufficientBalance(employeeId, leaveType, start, days);
        }

        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setLeaveType(leaveType);
        request.setStartDate(start);
        request.setEndDate(end);
        request.setDayPart(dayPart);
        request.setDays(days);
        request.setReason(dto.reason().trim());

        if (employee.getManager() == null) {
            request.setStatus(LeaveStatus.APPROVED);
            request.setDecidedBy(employee);
            request.setDecidedAt(OffsetDateTime.now(clock));
        } else {
            request.setStatus(LeaveStatus.PENDING);
        }

        return LeaveRequestView.from(leaveRequestRepository.save(request));
    }

    @Transactional
    public LeaveRequestView cancelLeaveRequest(Long employeeId, Long requestId) {
        LeaveRequest request = findLeaveRequestOrThrow(requestId);

        if (!request.getEmployee().getId().equals(employeeId)) {
            throw new AccessDeniedException("You can only cancel your own requests");
        }

        LeaveStatus status = request.getStatus();
        if (status == LeaveStatus.APPROVED) {
            if (!request.getStartDate().isAfter(LocalDate.now(clock))) {
                throw new BusinessException("An approved request that has already started cannot be cancelled");
            }
        } else if (status != LeaveStatus.PENDING) {
            throw new BusinessException("A " + status + " request cannot be cancelled");
        }

        request.setStatus(LeaveStatus.CANCELLED);
        return LeaveRequestView.from(request);
    }

    @Transactional(readOnly = true)
    public Page<LeaveRequestView> getMyLeaveRequests(Long employeeId, LeaveStatus status,
                                                     String leaveType, String search, Pageable pageable) {
        Specification<LeaveRequest> spec = LeaveRequestSpecifications.applyLeaveFilters(
                LeaveRequestSpecifications.byEmployee(employeeId), status, leaveType, search, false);
        return leaveRequestRepository.findAll(spec, pageable).map(LeaveRequestView::from);
    }

    @Transactional(readOnly = true)
    public LeaveRequestView getById(Long employeeId, Long requestId) {
        LeaveRequest request = findLeaveRequestOrThrow(requestId);
        Employee owner = request.getEmployee();

        boolean isOwner = owner.getId().equals(employeeId);
        boolean isDirectManager = owner.getManager() != null
                && owner.getManager().getId().equals(employeeId);

        if (!isOwner && !isDirectManager) {
            throw new ResourceNotFoundException("Leave request not found");
        }
        return LeaveRequestView.from(request);
    }

    @Transactional(readOnly = true)
    public LeavePreview calculateLeavePreview(Long employeeId, String leaveTypeCode,
                                              LocalDate start, LocalDate end, DayPart dayPart) {
        String typeCode = leaveTypeCode.trim().toUpperCase();
        LeaveType leaveType = leaveTypeRepository.findByCode(typeCode)
                .orElseThrow(() -> new BusinessException("Unknown leave type: " + typeCode));

        DayPart part = (dayPart == null) ? DayPart.FULL : dayPart;
        BigDecimal days = workingDayService.calculateDays(start, end, part);

        if (leaveType.getDefaultDaysPerYear() == null) {
            return new LeavePreview(days, null, true, days.signum() > 0);
        }

        int year = start.getYear();
        LeaveEntitlement entitlement = entitlementRepository
                .findByEmployeeIdAndLeaveTypeIdAndYear(employeeId, leaveType.getId(), year)
                .orElseThrow(() -> new BusinessException(
                        "No " + leaveType.getName() + " entitlement for year " + year));

        BigDecimal remainingAfter = leaveBalanceService.calculateRemainingDays(entitlement, start).subtract(days);
        return new LeavePreview(days, remainingAfter, false,
                days.signum() > 0 && remainingAfter.signum() >= 0);
    }

    private void validateSufficientBalance(Long employeeId, LeaveType leaveType, LocalDate start, BigDecimal days) {
        int year = start.getYear();
        LeaveEntitlement entitlement = entitlementRepository
                .findWithLockByEmployeeIdAndLeaveTypeIdAndYear(employeeId, leaveType.getId(), year)
                .orElseThrow(() -> new BusinessException(
                        "No " + leaveType.getName() + " entitlement for year " + year));

        BigDecimal available = leaveBalanceService.calculateRemainingDays(entitlement, start);
        if (days.compareTo(available) > 0) {
            throw new BusinessException("Insufficient " + leaveType.getName()
                    + " balance: requested " + days + " day(s), available " + available);
        }
    }

    private LeaveRequest findLeaveRequestOrThrow(Long requestId) {
        return leaveRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found"));
    }
}