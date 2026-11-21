package com.gavioesfc.sorteio.controller;

import com.gavioesfc.sorteio.dto.AuthResponse;
import com.gavioesfc.sorteio.dto.LoginRequest;
import com.gavioesfc.sorteio.dto.RedefinirSenhaRequest;
import com.gavioesfc.sorteio.security.AdminCredentials;
import com.gavioesfc.sorteio.security.JwtUtil;
import com.gavioesfc.sorteio.service.PasswordResetMailer;
import com.gavioesfc.sorteio.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JwtUtil jwtUtil;
    private final AdminCredentials adminCredentials;
    private final PasswordResetService passwordResetService;
    private final PasswordResetMailer passwordResetMailer;

    public AuthController(JwtUtil jwtUtil, AdminCredentials adminCredentials,
                          PasswordResetService passwordResetService, PasswordResetMailer passwordResetMailer) {
        this.jwtUtil = jwtUtil;
        this.adminCredentials = adminCredentials;
        this.passwordResetService = passwordResetService;
        this.passwordResetMailer = passwordResetMailer;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        if (!adminCredentials.matches(request.username(), request.password())) {
            throw new BadCredentialsException("Credenciais inválidas");
        }

        String token = jwtUtil.generateToken(request.username());
        return ResponseEntity.ok(new AuthResponse(token, jwtUtil.getExpiration()));
    }

    /** "Esqueci minha senha": e-mails a one-time reset link to the configured address. */
    @PostMapping("/esqueci-senha")
    public ResponseEntity<Map<String, String>> esqueciSenha(
            @RequestHeader(value = "Origin", required = false) String origin) {
        passwordResetService.solicitar(passwordResetService.resolveBaseUrl(origin));
        return ResponseEntity.ok(Map.of("email", passwordResetMailer.getMaskedRecipient()));
    }

    /** Sets a new password using the token from the e-mail link. */
    @PostMapping("/redefinir-senha")
    public ResponseEntity<Void> redefinirSenha(@Valid @RequestBody RedefinirSenhaRequest request) {
        passwordResetService.redefinir(request.token(), request.novaSenha());
        return ResponseEntity.noContent().build();
    }
}
