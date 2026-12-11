package com.leaveapp.service.leave;

import com.leaveapp.dto.response.CarryForwardSummary;
import com.leaveapp.entity.Employee;
import com.leaveapp.entity.LeaveEntitlement;
import com.leaveapp.entity.LeaveType;
import com.leaveapp.enums.Role;
import com.leaveapp.exception.BusinessException;
import com.leaveapp.repository.EmployeeRepository;
import com.leaveapp.repository.LeaveEntitlementRepository;
import com.leaveapp.repository.LeaveTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CarryForwardServiceTest {

    private static final long MANAGER_ID = 10L;
    private static final long STAFF_ID = 20L;

    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private LeaveTypeRepository leaveTypeRepository;
    @Mock
    private LeaveEntitlementRepository entitlementRepository;
    @Mock
    private LeaveBalanceService leaveBalanceService;

    private CarryForwardService service;
    private LeaveType annual;
    private LeaveType sick;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T00:00:00Z"), ZoneId.of("Asia/Kuala_Lumpur"));
        service = new CarryForwardService(
                employeeRepository, leaveTypeRepository, entitlementRepository, leaveBalanceService, clock);

        annual = leaveType(1L);
        sick = leaveType(2L);
        Employee manager = employee(MANAGER_ID, Role.MANAGER, true);
        Employee worker = employee(STAFF_ID, Role.STAFF, true);

        when(employeeRepository.findById(MANAGER_ID)).thenReturn(Optional.of(manager));
        when(employeeRepository.findByActiveTrue()).thenReturn(List.of(worker));
        when(leaveTypeRepository.findByCode("ANNUAL")).thenReturn(Optional.of(annual));
        when(leaveTypeRepository.findByDefaultDaysPerYearIsNotNull()).thenReturn(List.of(annual, sick));
    }

    @Test
    @DisplayName("Carries at most 5 unused Annual days")
    void capsCarryForwardAtFiveDays() {
        given2025AnnualAvailable("14.0");

        LeaveEntitlement annual2026 = savedFor(runAndCaptureSaved(2025), annual);

        assertDays("5.0", annual2026.getCarriedForwardDays());
    }

    @Test
    @DisplayName("Carries the whole balance when it is below the cap")
    void carriesWholeBalanceWhenBelowCap() {
        given2025AnnualAvailable("3.0");

        LeaveEntitlement annual2026 = savedFor(runAndCaptureSaved(2025), annual);

        assertDays("3.0", annual2026.getCarriedForwardDays());
    }

    @Test
    @DisplayName("Carries nothing when the employee has no entitlement for the source year")
    void carriesNothingWithoutSourceYearEntitlement() {
        LeaveEntitlement annual2026 = savedFor(runAndCaptureSaved(2025), annual);

        assertDays("0.0", annual2026.getCarriedForwardDays());
        verifyNoInteractions(leaveBalanceService);
    }

    @Test
    @DisplayName("Sick leave is never carried forward")
    void sickLeaveIsNotCarriedForward() {
        given2025AnnualAvailable("14.0");

        LeaveEntitlement sick2026 = savedFor(runAndCaptureSaved(2025), sick);

        BigDecimal carried = sick2026.getCarriedForwardDays();
        assertTrue(carried == null || carried.compareTo(BigDecimal.ZERO) == 0,
                "Sick leave must not have carried days");
    }

    @Test
    @DisplayName("Creates next year's entitlements and returns a getStaffLeaveSummary")
    void createsNextYearEntitlementsAndReturnsSummary() {
        given2025AnnualAvailable("14.0");

        CarryForwardSummary summary = service.runYearEndCarryForward(MANAGER_ID, 2025);

        assertEquals(2025, summary.fromYear());
        assertEquals(2026, summary.toYear());
        assertEquals(1, summary.employeesProcessed());

        ArgumentCaptor<LeaveEntitlement> captor = ArgumentCaptor.forClass(LeaveEntitlement.class);
        verify(entitlementRepository, atLeastOnce()).save(captor.capture());
        assertTrue(captor.getAllValues().stream().allMatch(e -> e.getYear() == 2026),
                "All saved entitlements must be for the next year");
        assertDays("14.0", savedFor(captor.getAllValues(), annual).getTotalDays());
    }

    @Test
    @DisplayName("Running twice sets the carried days again, it does not add to them")
    void runningTwiceDoesNotDoubleTheCarryForward() {
        given2025AnnualAvailable("14.0");
        LeaveEntitlement existing2026 = new LeaveEntitlement();
        existing2026.setCarriedForwardDays(new BigDecimal("5.0"));
        when(entitlementRepository.findByEmployeeIdAndLeaveTypeIdAndYear(STAFF_ID, 1L, 2026))
                .thenReturn(Optional.of(existing2026));

        service.runYearEndCarryForward(MANAGER_ID, 2025);
        service.runYearEndCarryForward(MANAGER_ID, 2025);

        assertDays("5.0", existing2026.getCarriedForwardDays());
    }

    @Test
    @DisplayName("A staff member cannot runYearEndCarryForward the carry-forward process")
    void staffCannotRunCarryForward() {
        Employee notAManager = employee(30L, Role.STAFF, true);
        when(employeeRepository.findById(30L)).thenReturn(Optional.of(notAManager));

        assertThrows(AccessDeniedException.class, () -> service.runYearEndCarryForward(30L, 2025));
        verify(entitlementRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cannot carry forward from a future year")
    void rejectsFutureYear() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.runYearEndCarryForward(MANAGER_ID, 2027));

        assertEquals("Cannot carry forward from a future year", ex.getMessage());
        verify(entitlementRepository, never()).save(any());
    }
    
    private void given2025AnnualAvailable(String days) {
        LeaveEntitlement entitlement2025 = new LeaveEntitlement();
        when(entitlementRepository.findByEmployeeIdAndLeaveTypeIdAndYear(STAFF_ID, 1L, 2025))
                .thenReturn(Optional.of(entitlement2025));
        when(leaveBalanceService.calculateRemainingDays(entitlement2025, LocalDate.of(2025, 12, 31)))
                .thenReturn(new BigDecimal(days));
    }

    private List<LeaveEntitlement> runAndCaptureSaved(int fromYear) {
        service.runYearEndCarryForward(MANAGER_ID, fromYear);
        ArgumentCaptor<LeaveEntitlement> captor = ArgumentCaptor.forClass(LeaveEntitlement.class);
        verify(entitlementRepository, atLeastOnce()).save(captor.capture());
        return captor.getAllValues();
    }

    private LeaveEntitlement savedFor(List<LeaveEntitlement> saved, LeaveType type) {
        return saved.stream()
                .filter(e -> e.getLeaveType() == type)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No entitlement saved for leave type " + type.getId()));
    }

    private void assertDays(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "Expected " + expected + " days but was " + actual);
    }

    private LeaveType leaveType(long id) {
        LeaveType type = mock(LeaveType.class);
        when(type.getId()).thenReturn(id);
        when(type.getDefaultDaysPerYear()).thenReturn(new BigDecimal("14.0"));
        return type;
    }

    private Employee employee(long id, Role role, boolean active) {
        Employee employee = mock(Employee.class);
        when(employee.getId()).thenReturn(id);
        when(employee.getRole()).thenReturn(role);
        when(employee.isActive()).thenReturn(active);
        return employee;
    }
}