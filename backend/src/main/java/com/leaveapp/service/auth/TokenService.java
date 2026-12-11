package com.leaveapp.service.auth;

import com.leaveapp.entity.Employee;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class TokenService {

    public record IssuedToken(String value, Instant expiresAt) {
    }

    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final long expiryMinutes;

    public TokenService(JwtEncoder jwtEncoder, Clock clock,
                        @Value("${app.jwt.expiry-minute}") long expiryMinutes) {
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.expiryMinutes = expiryMinutes;
    }

    public IssuedToken issue(Employee employee) {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(expiryMinutes, ChronoUnit.MINUTES);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("leave-app")
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(String.valueOf(employee.getId()))
                .claim("role", employee.getRole().name())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }
}