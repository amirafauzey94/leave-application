package com.leaveapp.service.leave;

import com.leaveapp.dto.response.CarryForwardSummary;
import com.leaveapp.entity.Employee;
import com.leaveapp.entity.LeaveEntitlement;
import com.leaveapp.entity.LeaveType;
import com.leaveapp.enums.Role;
import com.leaveapp.exception.BusinessException;
import com.leaveapp.exception.ResourceNotFoundException;
import com.leaveapp.repository.EmployeeRepository;
import com.leaveapp.repository.LeaveEntitlementRepository;
import com.leaveapp.repository.LeaveTypeRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class CarryForwardService {

    private static final BigDecimal MAX_CARRY_FORWARD_DAYS = new BigDecimal("5.0");
    private static final String ANNUAL = "ANNUAL";

    private final EmployeeRepository employeeRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveEntitlementRepository entitlementRepository;
    private final LeaveBalanceService leaveBalanceService;
    private final Clock clock;

    public CarryForwardService(EmployeeRepository employeeRepository,
                               LeaveTypeRepository leaveTypeRepository,
                               LeaveEntitlementRepository entitlementRepository,
                               LeaveBalanceService leaveBalanceService,
                               Clock clock) {
        this.employeeRepository = employeeRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.entitlementRepository = entitlementRepository;
        this.leaveBalanceService = leaveBalanceService;
        this.clock = clock;
    }

    @Transactional
    public CarryForwardSummary runYearEndCarryForward(Long actingEmployeeId, int fromYear) {
        requireActiveManager(actingEmployeeId);

        if (fromYear > LocalDate.now(clock).getYear()) {
            throw new BusinessException("Cannot carry forward from a future year");
        }
        int toYear = fromYear + 1;

        LeaveType annual = leaveTypeRepository.findByCode(ANNUAL)
                .orElseThrow(() -> new ResourceNotFoundException("Annual leave type not found"));
        List<LeaveType> limitedTypes = leaveTypeRepository.findByDefaultDaysPerYearIsNotNull();

        int processed = 0;
        for (Employee employee : employeeRepository.findByActiveTrue()) {
            BigDecimal carry = BigDecimal.ZERO.setScale(1);

            LeaveEntitlement current = entitlementRepository
                    .findByEmployeeIdAndLeaveTypeIdAndYear(employee.getId(), annual.getId(), fromYear)
                    .orElse(null);
            if (current != null) {
                BigDecimal unused = leaveBalanceService.calculateRemainingDays(current, LocalDate.of(fromYear, 12, 31));
                carry = unused.min(MAX_CARRY_FORWARD_DAYS);
            }

            for (LeaveType type : limitedTypes) {
                LeaveEntitlement target = entitlementRepository
                        .findByEmployeeIdAndLeaveTypeIdAndYear(employee.getId(), type.getId(), toYear)
                        .orElseGet(() -> newEntitlement(employee, type, toYear));

                if (type.getId().equals(annual.getId())) {
                    target.setCarriedForwardDays(carry);
                }
                entitlementRepository.save(target);
            }
            processed++;
        }

        return new CarryForwardSummary(fromYear, toYear, processed);
    }

    private LeaveEntitlement newEntitlement(Employee employee, LeaveType type, int year) {
        LeaveEntitlement entitlement = new LeaveEntitlement();
        entitlement.setEmployee(employee);
        entitlement.setLeaveType(type);
        entitlement.setYear(year);
        entitlement.setTotalDays(type.getDefaultDaysPerYear());
        return entitlement;
    }

    private void requireActiveManager(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        if (!employee.isActive() || employee.getRole() != Role.MANAGER) {
            throw new AccessDeniedException("Only managers can run the carry forward process");
        }
    }
}