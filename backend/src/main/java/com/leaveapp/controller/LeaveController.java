package com.leaveapp.controller;

import com.leaveapp.dto.request.ApplyLeaveRequest;
import com.leaveapp.dto.response.LeaveBalanceView;
import com.leaveapp.dto.response.LeavePreview;
import com.leaveapp.dto.response.LeaveRequestView;
import com.leaveapp.dto.response.PageResponse;
import com.leaveapp.enums.DayPart;
import com.leaveapp.enums.LeaveStatus;
import com.leaveapp.service.leave.LeaveBalanceService;
import com.leaveapp.service.leave.LeaveRequestService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/leaves")
public class LeaveController {

    private final LeaveRequestService leaveRequestService;
    private final LeaveBalanceService leaveBalanceService;
    private final Clock clock;

    public LeaveController(LeaveRequestService leaveRequestService,
                           LeaveBalanceService leaveBalanceService,
                           Clock clock) {
        this.leaveRequestService = leaveRequestService;
        this.leaveBalanceService = leaveBalanceService;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeaveRequestView submitLeaveRequest(@AuthenticationPrincipal Jwt jwt,
                                  @Valid @RequestBody ApplyLeaveRequest request) {
        return leaveRequestService.submitLeaveRequest(employeeId(jwt), request);
    }

    @GetMapping("/me")
    public PageResponse<LeaveRequestView> getMyLeaveRequests(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) String leaveType,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(
                leaveRequestService.getMyLeaveRequests(employeeId(jwt), status, leaveType, search, pageable));
    }

    @GetMapping("/{id}")
    public LeaveRequestView getById(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return leaveRequestService.getById(employeeId(jwt), id);
    }

    @GetMapping("/preview")
    public LeavePreview calculateLeavePreview(@AuthenticationPrincipal Jwt jwt,
                                @RequestParam String leaveType,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                                @RequestParam(required = false) DayPart dayPart) {
        return leaveRequestService.calculateLeavePreview(employeeId(jwt), leaveType, startDate, endDate, dayPart);
    }

    @PostMapping("/{id}/cancel")
    public LeaveRequestView cancelLeaveRequest(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return leaveRequestService.cancelLeaveRequest(employeeId(jwt), id);
    }

    @GetMapping("/balance")
    public List<LeaveBalanceView> getLeaveBalancesForYear(@AuthenticationPrincipal Jwt jwt,
                                          @RequestParam(required = false) Integer year) {
        int targetYear = (year == null) ? LocalDate.now(clock).getYear() : year;
        return leaveBalanceService.getLeaveBalancesForYear(employeeId(jwt), targetYear);
    }

    private Long employeeId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}