package com.leaveapp.service.auth;

import com.leaveapp.dto.request.LoginRequest;
import com.leaveapp.dto.response.LoginResponse;
import com.leaveapp.dto.response.UserInfo;
import com.leaveapp.entity.Employee;
import com.leaveapp.exception.ResourceNotFoundException;
import com.leaveapp.repository.EmployeeRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;

@Service
public class AuthService {

    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final Clock clock;

    public AuthService(EmployeeRepository employeeRepository, PasswordEncoder passwordEncoder,
                       TokenService tokenService, Clock clock) {
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    public LoginResponse login(LoginRequest request) {
        Employee employee = employeeRepository.findByEmail(request.email().trim().toLowerCase())
                .orElse(null);

        if (employee == null
                || !employee.isActive()
                || !passwordEncoder.matches(request.password(), employee.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        TokenService.IssuedToken issued = tokenService.issue(employee);
        return new LoginResponse(
                issued.value(),
                "Bearer",
                OffsetDateTime.ofInstant(issued.expiresAt(), clock.getZone()),
                toUserInfo(employee));
    }

    public UserInfo currentUser(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        return toUserInfo(employee);
    }

    private UserInfo toUserInfo(Employee e) {
        return new UserInfo(e.getId(), e.getEmployeeNo(), e.getName(), e.getEmail(), e.getJobTitle(), e.getRole());
    }
}