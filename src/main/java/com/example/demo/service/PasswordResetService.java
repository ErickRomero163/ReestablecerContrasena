/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.example.demo.service;

/**
 *
 * @author erick
 */
import com.example.demo.dto.ApiMessage;
import com.example.demo.dto.PasswordResetRequestDto;
import com.example.demo.entity.PasswordResetToken;
import com.example.demo.entity.User;
import com.example.demo.repository.PasswordResetTokenRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.util.TokenUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.example.demo.dto.PasswordResetConfirmDto;
import com.example.demo.util.PasswordPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import com.example.demo.entity.PasswordResetToken;
import java.time.Instant;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import com.example.demo.entity.AuditSecurityEvent;
import com.example.demo.entity.PasswordResetRequestLog;
import com.example.demo.repository.AuditSecurityEventRepository;
import com.example.demo.repository.PasswordResetRequestLogRepository;

@Service
public class PasswordResetService {

    private final UserRepository userRepo;
    private final PasswordResetTokenRepository tokenRepo;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final PasswordResetRequestLogRepository requestLogRepo;
private final AuditSecurityEventRepository auditRepo;
private final EmailService emailService;
    @Value("${app.frontendBaseUrl:http://localhost:4200}")
    private String frontendBaseUrl;

    @Value("${app.resetTokenMinutes:15}")
    private long tokenMinutes;

    public PasswordResetService(UserRepository userRepo,
                            PasswordResetTokenRepository tokenRepo,
                            PasswordResetRequestLogRepository requestLogRepo,
                            AuditSecurityEventRepository auditRepo, EmailService emailService) {
    this.userRepo = userRepo;
    this.tokenRepo = tokenRepo;
    this.requestLogRepo = requestLogRepo;
    this.auditRepo = auditRepo;
    this.emailService=emailService;
}

    public ApiMessage requestReset(PasswordResetRequestDto dto, String ip, String userAgent) {
    String email = (dto.getEmail() == null) ? "" : dto.getEmail().trim().toLowerCase();

    // Respuesta genérica siempre
    ApiMessage generic = new ApiMessage("Si el correo está registrado, se enviará un enlace de restablecimiento.");

    // RB3: rate limit 5/h por email+ip
    Instant since = Instant.now().minus(java.time.Duration.ofHours(1));
    long recent = requestLogRepo.countRecent(email, ip, since);

    // Guardamos SIEMPRE el intento (para contar)
    PasswordResetRequestLog log = new PasswordResetRequestLog();
    log.setEmailNormalized(email);
    log.setIp(ip);
    requestLogRepo.save(log);

    if (recent >= 5) {
        audit("PASSWORD_RESET_REQUEST", email, null, ip, userAgent, "FAIL", "rate_limited");
        return generic; // no revelamos nada
    }

    Optional<User> userOpt = userRepo.findByEmailIgnoreCase(email);
    if (userOpt.isEmpty() || !userOpt.get().isEnabled()) {
        audit("PASSWORD_RESET_REQUEST", email, null, ip, userAgent, "SUCCESS", "generic_no_disclosure");
        return generic;
    }

    User user = userOpt.get();

    String rawToken = TokenUtil.generateRawToken();
    String tokenHash = TokenUtil.sha256Base64(rawToken);

    PasswordResetToken prt = new PasswordResetToken();
    prt.setUser(user);
    prt.setTokenHash(tokenHash);
    prt.setCreatedAt(Instant.now());
    prt.setExpiresAt(Instant.now().plus(java.time.Duration.ofMinutes(tokenMinutes)));
    prt.setUsedAt(null);
    prt.setRequestIp(ip);
    prt.setRequestUserAgent(userAgent);

    tokenRepo.save(prt);

    String link = frontendBaseUrl + "/reset-password?token=" + rawToken;
emailService.sendPasswordResetEmail(user.getEmail(), link);
    audit("PASSWORD_RESET_REQUEST", email, user.getId(), ip, userAgent, "SUCCESS", "token_issued");
    return generic;
}
    
public ApiMessage confirmReset(PasswordResetConfirmDto dto, String ip, String userAgent) {

    try {
        if (dto.getToken() == null || dto.getToken().isBlank()) {
            audit("PASSWORD_RESET_CONFIRM", null, null, ip, userAgent, "FAIL", "token_blank");
            throw new IllegalArgumentException("Token inválido o expirado.");
        }

        if (dto.getNewPassword() == null || dto.getConfirmPassword() == null ||
            !dto.getNewPassword().equals(dto.getConfirmPassword())) {
            audit("PASSWORD_RESET_CONFIRM", null, null, ip, userAgent, "FAIL", "password_mismatch");
            throw new IllegalArgumentException("Las contraseñas no coinciden.");
        }

        if (!PasswordPolicy.isValid(dto.getNewPassword())) {
            audit("PASSWORD_RESET_CONFIRM", null, null, ip, userAgent, "FAIL", "password_policy_failed");
            throw new IllegalArgumentException(
                "La contraseña debe tener 12+ caracteres e incluir mayúscula, minúscula, número y símbolo."
            );
        }

        String tokenHash = TokenUtil.sha256Base64(dto.getToken());

        PasswordResetToken prt = tokenRepo.findByTokenHash(tokenHash)
            .orElseThrow(() -> new IllegalArgumentException("Token inválido o expirado."));

        // Ya tenemos user aquí
        User user = prt.getUser();

        if (prt.getUsedAt() != null) {
            audit("PASSWORD_RESET_CONFIRM", user.getEmail(), user.getId(), ip, userAgent, "FAIL", "token_already_used");
            throw new IllegalArgumentException("Token inválido o expirado.");
        }

        if (prt.getExpiresAt().isBefore(Instant.now())) {
            audit("PASSWORD_RESET_CONFIRM", user.getEmail(), user.getId(), ip, userAgent, "FAIL", "token_expired");
            throw new IllegalArgumentException("Token inválido o expirado.");
        }

        // Cambiar password (BCrypt)
        user.setPasswordHash(encoder.encode(dto.getNewPassword()));
        userRepo.save(user);

        // Marcar token usado
        prt.setUsedAt(Instant.now());
        tokenRepo.save(prt);

        // Auditoría SUCCESS
        audit("PASSWORD_RESET_CONFIRM", user.getEmail(), user.getId(), ip, userAgent, "SUCCESS", "password_changed");

        return new ApiMessage("Contraseña actualizada correctamente.");

    } catch (RuntimeException ex) {
        // Si algo falló antes de encontrar usuario/token, igual dejamos registro
        // (ojo: puede duplicar si ya auditaste antes, pero no pasa nada para la tarea)
        // Si quieres que NO duplique, luego lo refinamos.
        if (ex instanceof IllegalArgumentException) {
            // ya tiene mensaje controlado
        }
        throw ex;
    }
}
    
    private void audit(String eventType, String email, Long userId,
                   String ip, String userAgent, String result, String detail) {
    AuditSecurityEvent ev = new AuditSecurityEvent();
    ev.setEventType(eventType);
    ev.setEmail(email);
    ev.setUserId(userId);
    ev.setIp(ip);
    ev.setUserAgent(userAgent);
    ev.setResult(result);
    ev.setDetail(detail);
    auditRepo.save(ev);
}
}