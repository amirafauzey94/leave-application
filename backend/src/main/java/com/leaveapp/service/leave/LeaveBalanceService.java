package com.leaveapp.service.leave;

import com.leaveapp.dto.response.LeaveBalanceView;
import com.leaveapp.entity.LeaveEntitlement;
import com.leaveapp.entity.LeaveType;
import com.leaveapp.enums.LeaveStatus;
import com.leaveapp.repository.LeaveEntitlementRepository;
import com.leaveapp.repository.LeaveRequestRepository;
import com.leaveapp.repository.LeaveTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class LeaveBalanceService {

    public static final List<LeaveStatus> ACTIVE_STATUSES = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(1);

    private final LeaveEntitlementRepository entitlementRepository;
    private final LeaveRequestRepository requestRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final Clock clock;

    public LeaveBalanceService(LeaveEntitlementRepository entitlementRepository,
                               LeaveRequestRepository requestRepository,
                               LeaveTypeRepository leaveTypeRepository,
                               Clock clock) {
        this.entitlementRepository = entitlementRepository;
        this.requestRepository = requestRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<LeaveBalanceView> getLeaveBalancesForYear(Long employeeId, int year) {
        LocalDate referenceDate = balanceDateForYear(year);
        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = LocalDate.of(year, 12, 31);

        List<LeaveBalanceView> balances = new ArrayList<>();

        for (LeaveEntitlement e : entitlementRepository.findByEmployeeIdAndYear(employeeId, year)) {
            balances.add(new LeaveBalanceView(
                    e.getLeaveType().getCode(),
                    year,
                    false,
                    e.getTotalDays(),
                    e.getCarriedForwardDays(),
                    sumDaysUsedInEntitlementYear(e),
                    calculateRemainingDays(e, referenceDate)));
        }

        for (LeaveType type : leaveTypeRepository.findByDefaultDaysPerYearIsNull()) {
            BigDecimal used = sumPendingAndApprovedDays(employeeId, type.getId(), yearStart, yearEnd);
            balances.add(new LeaveBalanceView(type.getCode(), year, true, null, null, used, null));
        }

        balances.sort(Comparator.comparing(LeaveBalanceView::leaveType));
        return balances;
    }

    public BigDecimal calculateRemainingDays(LeaveEntitlement entitlement, LocalDate startDate) {
        int year = entitlement.getYear();
        Long employeeId = entitlement.getEmployee().getId();
        Long leaveTypeId = entitlement.getLeaveType().getId();

        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = LocalDate.of(year, 12, 31);
        LocalDate carryExpiry = LocalDate.of(year, 3, 31);

        BigDecimal totalUsed = sumPendingAndApprovedDays(employeeId, leaveTypeId, yearStart, yearEnd);
        BigDecimal usedBeforeExpiry = sumPendingAndApprovedDays(employeeId, leaveTypeId, yearStart, carryExpiry);

        BigDecimal carried = entitlement.getCarriedForwardDays();
        BigDecimal carriedUsed = usedBeforeExpiry.min(carried);
        BigDecimal regularUsed = totalUsed.subtract(carriedUsed);

        BigDecimal available = entitlement.getTotalDays().subtract(regularUsed);
        if (!startDate.isAfter(carryExpiry)) {
            available = available.add(carried.subtract(carriedUsed));
        }
        return available.max(ZERO);
    }

    private BigDecimal sumDaysUsedInEntitlementYear(LeaveEntitlement entitlement) {
        int year = entitlement.getYear();
        return sumPendingAndApprovedDays(entitlement.getEmployee().getId(), entitlement.getLeaveType().getId(),
                LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    private BigDecimal sumPendingAndApprovedDays(Long employeeId, Long leaveTypeId, LocalDate from, LocalDate to) {
        BigDecimal sum = requestRepository.sumDays(employeeId, leaveTypeId, ACTIVE_STATUSES, from, to);
        return sum == null ? ZERO : sum;
    }

    private LocalDate balanceDateForYear(int year) {
        LocalDate today = LocalDate.now(clock);
        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = LocalDate.of(year, 12, 31);
        if (today.isBefore(yearStart)) {
            return yearStart;
        }
        if (today.isAfter(yearEnd)) {
            return yearEnd;
        }
        return today;
    }
}