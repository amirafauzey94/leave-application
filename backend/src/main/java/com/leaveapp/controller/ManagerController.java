package com.leaveapp.controller;

import com.leaveapp.dto.response.CarryForwardSummary;
import com.leaveapp.dto.response.LeaveRequestView;
import com.leaveapp.dto.response.ManagerSummary;
import com.leaveapp.dto.response.PageResponse;
import com.leaveapp.enums.LeaveStatus;
import com.leaveapp.service.leave.CarryForwardService;
import com.leaveapp.service.leave.LeaveApprovalService;
import com.leaveapp.service.leave.ManagerSummaryService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/manager")
@PreAuthorize("hasRole('MANAGER')")
public class ManagerController {

    private final LeaveApprovalService approvalService;
    private final CarryForwardService carryForwardService;
    private final ManagerSummaryService managerSummaryService;

    public ManagerController(LeaveApprovalService approvalService, CarryForwardService carryForwardService, ManagerSummaryService managerSummaryService) {
        this.approvalService = approvalService;
        this.carryForwardService = carryForwardService;
        this.managerSummaryService = managerSummaryService;
    }

    @GetMapping("/requests")
    public PageResponse<LeaveRequestView> getStaffLeaveRequests(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) String leaveType,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(
                approvalService.getStaffLeaveRequests(managerId(jwt), status, leaveType, search, pageable));
    }

    @PostMapping("/requests/{id}/approve")
    public LeaveRequestView approveLeaveRequest(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return approvalService.approveLeaveRequest(managerId(jwt), id);
    }

    @PostMapping("/requests/{id}/reject")
    public LeaveRequestView rejectLeaveRequest(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return approvalService.rejectLeaveRequest(managerId(jwt), id);
    }

    @PostMapping("/carry-forward")
    public CarryForwardSummary runYearEndCarryForward(@AuthenticationPrincipal Jwt jwt, @RequestParam int fromYear) {
        return carryForwardService.runYearEndCarryForward(managerId(jwt), fromYear);
    }

    @GetMapping("/summary")
    public ManagerSummary getStaffLeaveSummary(@AuthenticationPrincipal Jwt jwt) {
        return managerSummaryService.getStaffLeaveSummary(Long.valueOf(jwt.getSubject()));
    }

    private Long managerId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}