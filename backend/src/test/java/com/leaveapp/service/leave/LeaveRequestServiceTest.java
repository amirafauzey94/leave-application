package com.leaveapp.service.leave;

import com.leaveapp.dto.request.ApplyLeaveRequest;
import com.leaveapp.entity.Employee;
import com.leaveapp.entity.LeaveEntitlement;
import com.leaveapp.entity.LeaveRequest;
import com.leaveapp.entity.LeaveType;
import com.leaveapp.enums.DayPart;
import com.leaveapp.enums.LeaveStatus;
import com.leaveapp.exception.BusinessException;
import com.leaveapp.repository.EmployeeRepository;
import com.leaveapp.repository.LeaveEntitlementRepository;
import com.leaveapp.repository.LeaveRequestRepository;
import com.leaveapp.repository.LeaveTypeRepository;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LeaveRequestServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private static final LocalDate START = LocalDate.of(2026, 12, 15);
    private static final LocalDate END = LocalDate.of(2026, 12, 16);

    @Mock private EmployeeRepository employeeRepository;
    @Mock private LeaveTypeRepository leaveTypeRepository;
    @Mock private LeaveEntitlementRepository entitlementRepository;
    @Mock private LeaveRequestRepository leaveRequestRepository;
    @Mock private WorkingDayService workingDayService;
    @Mock private LeaveBalanceService leaveBalanceService;

    private LeaveRequestService service;

    private Employee manager;
    private Employee staff;
    private LeaveType annual;
    private LeaveEntitlement entitlement;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T02:00:00Z"), ZoneId.of("Asia/Kuala_Lumpur"));
        service = new LeaveRequestService(employeeRepository, leaveTypeRepository, entitlementRepository,
                leaveRequestRepository, workingDayService, leaveBalanceService, clock);

        manager = employee(2L, null);
        staff = employee(1L, manager);
        annual = leaveType(10L, "Annual Leave", new BigDecimal("14"));
        entitlement = mock(LeaveEntitlement.class);

        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void submit_createsPendingRequest_whenEmployeeHasManager() {
        givenValidSubmission(new BigDecimal("2"), new BigDecimal("14"));

        service.submitLeaveRequest(1L, new ApplyLeaveRequest("annual", START, END, null, "  Family trip  "));

        LeaveRequest saved = savedRequest();
        assertEquals(LeaveStatus.PENDING, saved.getStatus());
        assertEquals(new BigDecimal("2"), saved.getDays());
        assertEquals("Family trip", saved.getReason());
        assertEquals(DayPart.FULL, saved.getDayPart());
        assertSame(staff, saved.getEmployee());
        assertNull(saved.getDecidedBy());
    }

    @Test
    void submit_isRejected_whenStartDateIsInThePast() {
        LocalDate yesterday = TODAY.minusDays(1);
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(staff));
        when(leaveTypeRepository.findByCode("ANNUAL")).thenReturn(Optional.of(annual));
        when(workingDayService.calculateDays(yesterday, TODAY, DayPart.FULL)).thenReturn(BigDecimal.ONE);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                service.submitLeaveRequest(1L, new ApplyLeaveRequest("ANNUAL", yesterday, TODAY, null, "test")));

        assertEquals("Start date cannot be in the past", ex.getMessage());
        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void submit_isRejected_whenItOverlapsAnotherActiveRequest() {
        givenValidSubmission(new BigDecimal("2"), new BigDecimal("14"));
        when(leaveRequestRepository.countOverlapping(eq(1L), any(), eq(START), eq(END))).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                service.submitLeaveRequest(1L, new ApplyLeaveRequest("ANNUAL", START, END, null, "test")));

        assertTrue(ex.getMessage().contains("overlaps"));
        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void submit_isRejected_whenBalanceIsNotEnough() {
        givenValidSubmission(new BigDecimal("2"), new BigDecimal("1"));

        BusinessException ex = assertThrows(BusinessException.class, () ->
                service.submitLeaveRequest(1L, new ApplyLeaveRequest("ANNUAL", START, END, null, "test")));

        assertTrue(ex.getMessage().startsWith("Insufficient Annual Leave balance"));
        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    void submit_skipsBalanceCheck_forUnpaidLeave() {
        LeaveType unpaid = leaveType(11L, "Unpaid Leave", null);
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(staff));
        when(leaveTypeRepository.findByCode("UNPAID")).thenReturn(Optional.of(unpaid));
        when(workingDayService.calculateDays(START, END, DayPart.FULL)).thenReturn(new BigDecimal("20"));

        service.submitLeaveRequest(1L, new ApplyLeaveRequest("UNPAID", START, END, null, "test"));

        assertEquals(LeaveStatus.PENDING, savedRequest().getStatus());
        verifyNoInteractions(entitlementRepository);
        verifyNoInteractions(leaveBalanceService);
    }

    @Test
    void submit_isApprovedAutomatically_whenEmployeeHasNoManager() {
        when(employeeRepository.findById(2L)).thenReturn(Optional.of(manager));
        when(leaveTypeRepository.findByCode("ANNUAL")).thenReturn(Optional.of(annual));
        when(workingDayService.calculateDays(START, END, DayPart.FULL)).thenReturn(new BigDecimal("2"));
        when(entitlementRepository.findWithLockByEmployeeIdAndLeaveTypeIdAndYear(2L, 10L, 2026))
                .thenReturn(Optional.of(entitlement));
        when(leaveBalanceService.calculateRemainingDays(entitlement, START)).thenReturn(new BigDecimal("14"));

        service.submitLeaveRequest(2L, new ApplyLeaveRequest("ANNUAL", START, END, null, "test"));

        LeaveRequest saved = savedRequest();
        assertEquals(LeaveStatus.APPROVED, saved.getStatus());
        assertSame(manager, saved.getDecidedBy());
        assertNotNull(saved.getDecidedAt());
    }

    @Test
    void cancel_pendingRequest_isCancelled() {
        LeaveRequest request = existingRequest(staff, LeaveStatus.PENDING, START);
        when(leaveRequestRepository.findById(5L)).thenReturn(Optional.of(request));

        service.cancelLeaveRequest(1L, 5L);

        assertEquals(LeaveStatus.CANCELLED, request.getStatus());
    }

    @Test
    void cancel_approvedRequestStartingInFuture_isCancelled() {
        LeaveRequest request = existingRequest(staff, LeaveStatus.APPROVED, START);
        when(leaveRequestRepository.findById(5L)).thenReturn(Optional.of(request));

        service.cancelLeaveRequest(1L, 5L);

        assertEquals(LeaveStatus.CANCELLED, request.getStatus());
    }

    @Test
    void cancel_approvedRequestThatAlreadyStarted_isRejected() {
        LeaveRequest request = existingRequest(staff, LeaveStatus.APPROVED, TODAY);
        when(leaveRequestRepository.findById(5L)).thenReturn(Optional.of(request));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.cancelLeaveRequest(1L, 5L));

        assertTrue(ex.getMessage().contains("already started"));
        assertEquals(LeaveStatus.APPROVED, request.getStatus());
    }

    @Test
    void cancel_someoneElsesRequest_isDenied() {
        LeaveRequest request = existingRequest(manager, LeaveStatus.PENDING, START);
        when(leaveRequestRepository.findById(5L)).thenReturn(Optional.of(request));

        assertThrows(AccessDeniedException.class, () -> service.cancelLeaveRequest(1L, 5L));

        assertEquals(LeaveStatus.PENDING, request.getStatus());
    }

    private void givenValidSubmission(BigDecimal days, BigDecimal available) {
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(staff));
        when(leaveTypeRepository.findByCode("ANNUAL")).thenReturn(Optional.of(annual));
        when(workingDayService.calculateDays(START, END, DayPart.FULL)).thenReturn(days);
        when(leaveRequestRepository.countOverlapping(eq(1L), any(), eq(START), eq(END))).thenReturn(0L);
        when(entitlementRepository.findWithLockByEmployeeIdAndLeaveTypeIdAndYear(1L, 10L, 2026))
                .thenReturn(Optional.of(entitlement));
        when(leaveBalanceService.calculateRemainingDays(entitlement, START)).thenReturn(available);
    }

    private LeaveRequest savedRequest() {
        ArgumentCaptor<LeaveRequest> captor = ArgumentCaptor.forClass(LeaveRequest.class);
        verify(leaveRequestRepository).save(captor.capture());
        return captor.getValue();
    }

    private LeaveRequest existingRequest(Employee owner, LeaveStatus status, LocalDate start) {
        LeaveRequest request = new LeaveRequest();
        request.setEmployee(owner);
        request.setLeaveType(annual);
        request.setStartDate(start);
        request.setEndDate(start);
        request.setDays(BigDecimal.ONE);
        request.setReason("test");
        request.setStatus(status);
        return request;
    }

    private Employee employee(Long id, Employee manager) {
        Employee employee = mock(Employee.class);
        when(employee.getId()).thenReturn(id);
        when(employee.isActive()).thenReturn(true);
        when(employee.getManager()).thenReturn(manager);
        return employee;
    }

    private LeaveType leaveType(Long id, String name, BigDecimal defaultDaysPerYear) {
        LeaveType type = mock(LeaveType.class);
        when(type.getId()).thenReturn(id);
        when(type.getName()).thenReturn(name);
        when(type.getDefaultDaysPerYear()).thenReturn(defaultDaysPerYear);
        return type;
    }
}