package com.leaveapp.controller;

import com.leaveapp.config.SecurityConfig;
import com.leaveapp.dto.response.LeavePreview;
import com.leaveapp.dto.response.LeaveRequestView;
import com.leaveapp.service.leave.LeaveBalanceService;
import com.leaveapp.service.leave.LeaveRequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LeaveController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret-1234",
        "app.cors.allowed-origins=http://localhost:4200"
})
class LeaveControllerTest {

    private static final String VALID_BODY = """
            {"leaveTypeCode":"ANNUAL","startDate":"2026-12-15","endDate":"2026-12-16","reason":"Family trip"}
            """;

    @Autowired private MockMvc mockMvc;

    @MockitoBean private LeaveRequestService leaveRequestService;
    @MockitoBean private LeaveBalanceService leaveBalanceService;

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock testClock() {
            return Clock.fixed(Instant.parse("2026-12-10T02:00:00Z"), ZoneId.of("Asia/Kuala_Lumpur"));
        }
    }

    @Test
    void submit_returns201_andCallsService_forLoggedInStaff() throws Exception {
        mockMvc.perform(post("/api/leaves")
                        .with(staff("1"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated());

        verify(leaveRequestService).submitLeaveRequest(eq(1L), any());
    }

    @Test
    void submit_returns401_withoutToken() throws Exception {
        mockMvc.perform(post("/api/leaves")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(leaveRequestService);
    }

    @Test
    void submit_returns400_whenReasonIsBlank() throws Exception {
        String bodyWithoutReason = """
                {"leaveTypeCode":"ANNUAL","startDate":"2026-12-15","endDate":"2026-12-16","reason":"  "}
                """;

        mockMvc.perform(post("/api/leaves")
                        .with(staff("1"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithoutReason))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(leaveRequestService);
    }

    @Test
    void me_returns200_andPageOfMyRequests() throws Exception {
        when(leaveRequestService.getMyLeaveRequests(eq(1L), any(), any(), any(), any()))
                .thenReturn(new PageImpl<LeaveRequestView>(List.of()));

        mockMvc.perform(get("/api/leaves/me").with(staff("1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void preview_isRoutedToPreviewEndpoint_notToGetById() throws Exception {
        when(leaveRequestService.calculateLeavePreview(eq(1L), eq("ANNUAL"), any(), any(), any()))
                .thenReturn(new LeavePreview(new BigDecimal("2"), new BigDecimal("12"), false, true));

        mockMvc.perform(get("/api/leaves/preview")
                        .param("leaveType", "ANNUAL")
                        .param("startDate", "2026-12-15")
                        .param("endDate", "2026-12-16")
                        .with(staff("1")))
                .andExpect(status().isOk());

        verify(leaveRequestService).calculateLeavePreview(
                eq(1L), eq("ANNUAL"),
                eq(LocalDate.of(2026, 12, 15)), eq(LocalDate.of(2026, 12, 16)), isNull());
    }

    @Test
    void balance_usesCurrentYear_whenYearIsNotGiven() throws Exception {
        when(leaveBalanceService.getLeaveBalancesForYear(1L, 2026)).thenReturn(List.of());

        mockMvc.perform(get("/api/leaves/balance").with(staff("1")))
                .andExpect(status().isOk());

        verify(leaveBalanceService).getLeaveBalancesForYear(1L, 2026);
    }

    @Test
    void balance_usesGivenYear_whenYearIsProvided() throws Exception {
        when(leaveBalanceService.getLeaveBalancesForYear(1L, 2027)).thenReturn(List.of());

        mockMvc.perform(get("/api/leaves/balance").param("year", "2027").with(staff("1")))
                .andExpect(status().isOk());

        verify(leaveBalanceService).getLeaveBalancesForYear(1L, 2027);
    }

    @Test
    void cancel_returns200_andCallsServiceWithTokenEmployee() throws Exception {
        mockMvc.perform(post("/api/leaves/5/cancel")
                        .with(staff("1"))
                        .with(csrf()))
                .andExpect(status().isOk());

        verify(leaveRequestService).cancelLeaveRequest(1L, 5L);
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor staff(String employeeId) {
        return jwt().jwt(j -> j.subject(employeeId))
                .authorities(new SimpleGrantedAuthority("ROLE_STAFF"));
    }
}