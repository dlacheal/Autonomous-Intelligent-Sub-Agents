package com.aisa.orchestrator.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

/**
 * CAPA 2 — JWT Authentication
 * OWASP Agentic AI 2026: ASI-04 (Identity & Access)
 */
@Slf4j
@Component
public class JwtService {

    @Value("${aisa.security.jwt.secret}")
    private String jwtSecret;

    @Value("${aisa.security.jwt.expiration-ms}")
    private long expirationMs;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String subject, String role, String origen) {
        return Jwts.builder()
                .subject(subject)
                .claims(Map.of("role", role, "origen", origen))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(getSigningKey())
                .compact();
    }

    public Claims validateToken(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isValid(String token) {
        try {
            validateToken(token);
            return true;
        } catch (Exception e) {
            log.warn("[AISA-SECURITY] Token inválido: {}", e.getMessage());
            return false;
        }
    }

    public String extractSubject(String token) {
        return validateToken(token).getSubject();
    }

    public String extractRole(String token) {
        return (String) validateToken(token).get("role");
    }

    public String extractOrigen(String token) {
        return (String) validateToken(token).get("origen");
    }
}