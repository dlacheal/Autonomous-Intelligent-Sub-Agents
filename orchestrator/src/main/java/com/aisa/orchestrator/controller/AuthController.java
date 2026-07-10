package com.aisa.orchestrator.controller;

import com.aisa.orchestrator.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Endpoint para generar tokens JWT
 * En producción esto se reemplaza por OAuth2/Keycloak
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final JwtService jwtService;

    @Value("${aisa.security.api-keys.aiva}")
    private String aivaApiKey;

    @Value("${aisa.security.api-keys.service}")
    private String serviceApiKey;

    @PostMapping("/token")
    public ResponseEntity<?> generateToken(@RequestBody Map<String, String> body) {
        String apiKey = body.get("apiKey");
        String origen = body.getOrDefault("origen", "api");

        if (apiKey == null || apiKey.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "apiKey requerida"));
        }

        // Validar API key y asignar rol
        String subject;
        String role;

        if (apiKey.equals(aivaApiKey)) {
            subject = "aiva-client";
            role = "AIVA";
        } else if (apiKey.equals(serviceApiKey)) {
            subject = "service-client";
            role = "SERVICE";
        } else {
            log.warn("[AISA-SECURITY] API key inválida desde origen={}", origen);
            return ResponseEntity.status(401).body(Map.of("error", "API key inválida"));
        }

        String token = jwtService.generateToken(subject, role, origen);

        log.info("[AISA-AUTH] Token generado para subject={} role={}", subject, role);

        return ResponseEntity.ok(Map.of(
                "token", token,
                "type", "Bearer",
                "subject", subject,
                "role", role));
    }
}