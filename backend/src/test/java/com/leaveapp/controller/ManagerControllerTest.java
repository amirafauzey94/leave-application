package com.leaveapp.controller;

import com.leaveapp.config.SecurityConfig;
import com.leaveapp.dto.response.CarryForwardSummary;
import com.leaveapp.dto.response.LeaveRequestView;
import com.leaveapp.dto.response.ManagerSummary;
import com.leaveapp.enums.LeaveStatus;
import com.leaveapp.service.leave.CarryForwardService;
import com.leaveapp.service.leave.LeaveApprovalService;
import com.leaveapp.service.leave.ManagerSummaryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ManagerController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret-1234",
        "app.cors.allowed-origins=http://localhost:4200"
})
class ManagerControllerTest {

    private static final String FORBIDDEN_MESSAGE = "You are not allowed to perform this action";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LeaveApprovalService approvalService;
    @MockitoBean
    private CarryForwardService carryForwardService;
    @MockitoBean
    private ManagerSummaryService managerSummaryService;

    @Test
    @DisplayName("requests: manager gets a page of the team's requests")
    void requests() throws Exception {
        when(approvalService.getStaffLeaveRequests(eq(10L), eq(LeaveStatus.PENDING), any(), eq("test"), any(Pageable.class)))
                .thenReturn(new PageImpl<LeaveRequestView>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/api/manager/requests")
                        .param("status", "PENDING")
                        .param("search", "test")
                        .with(managerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("requests: no token is 401")
    void requestsWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/manager/requests"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(approvalService);
    }

    @Test
    @DisplayName("requests: staff is 403")
    void requestsAsStaffIsForbidden() throws Exception {
        mockMvc.perform(get("/api/manager/requests").with(staffJwt()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(FORBIDDEN_MESSAGE));

        verifyNoInteractions(approvalService);
    }

    @Test
    @DisplayName("approveLeaveRequest: manager approves with their own id from the token")
    void approve() throws Exception {
        mockMvc.perform(post("/api/manager/requests/5/approve").with(managerJwt()))
                .andExpect(status().isOk());

        verify(approvalService).approveLeaveRequest(10L, 5L);
    }

    @Test
    @DisplayName("approveLeaveRequest: staff is 403 and nothing is approved")
    void approveAsStaffIsForbidden() throws Exception {
        mockMvc.perform(post("/api/manager/requests/5/approve").with(staffJwt()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(approvalService);
    }

    @Test
    @DisplayName("rejectLeaveRequest: manager rejects with their own id from the token")
    void reject() throws Exception {
        mockMvc.perform(post("/api/manager/requests/5/reject").with(managerJwt()))
                .andExpect(status().isOk());

        verify(approvalService).rejectLeaveRequest(10L, 5L);
    }

    @Test
    @DisplayName("rejectLeaveRequest: staff is 403 and nothing is rejected")
    void rejectAsStaffIsForbidden() throws Exception {
        mockMvc.perform(post("/api/manager/requests/5/reject").with(staffJwt()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(approvalService);
    }

    @Test
    @DisplayName("carryForward: manager gets the getStaffLeaveSummary of the runYearEndCarryForward")
    void carryForward() throws Exception {
        when(carryForwardService.runYearEndCarryForward(10L, 2026)).thenReturn(new CarryForwardSummary(2026, 2027, 6));

        mockMvc.perform(post("/api/manager/carry-forward")
                        .param("fromYear", "2026")
                        .with(managerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fromYear").value(2026))
                .andExpect(jsonPath("$.toYear").value(2027))
                .andExpect(jsonPath("$.employeesProcessed").value(6));
    }

    @Test
    @DisplayName("carryForward: no token is 401")
    void carryForwardWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/manager/carry-forward").param("fromYear", "2026"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(carryForwardService);
    }

    @Test
    @DisplayName("carryForward: staff is 403")
    void carryForwardAsStaffIsForbidden() throws Exception {
        mockMvc.perform(post("/api/manager/carry-forward")
                        .param("fromYear", "2026")
                        .with(staffJwt()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(FORBIDDEN_MESSAGE));

        verifyNoInteractions(carryForwardService);
    }

    @Test
    @DisplayName("getStaffLeaveSummary: manager gets the three dashboard numbers")
    void summary() throws Exception {
        when(managerSummaryService.getStaffLeaveSummary(10L)).thenReturn(new ManagerSummary(7L, 1L, 0L));

        mockMvc.perform(get("/api/manager/summary").with(managerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingReview").value(7))
                .andExpect(jsonPath("$.approvedThisMonth").value(1))
                .andExpect(jsonPath("$.onLeaveToday").value(0));
    }

    @Test
    @DisplayName("getStaffLeaveSummary: staff is 403")
    void summaryAsStaffIsForbidden() throws Exception {
        mockMvc.perform(get("/api/manager/summary").with(staffJwt()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(managerSummaryService);
    }

    private static JwtRequestPostProcessor managerJwt() {
        return jwt().jwt(j -> j.subject("10")).authorities(new SimpleGrantedAuthority("ROLE_MANAGER"));
    }

    private static JwtRequestPostProcessor staffJwt() {
        return jwt().jwt(j -> j.subject("20")).authorities(new SimpleGrantedAuthority("ROLE_STAFF"));
    }
}