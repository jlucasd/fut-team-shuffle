package com.gavioesfc.sorteio.service;

import com.gavioesfc.sorteio.exception.BusinessRuleException;
import com.gavioesfc.sorteio.model.entity.TokenRedefinicaoSenha;
import com.gavioesfc.sorteio.repository.TokenRedefinicaoSenhaRepository;
import com.gavioesfc.sorteio.security.AdminCredentials;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Base64;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;

/**
 * "Esqueci minha senha" for the single admin user: e-mails a one-time link to
 * the configured address; opening it lets the user choose a new password,
 * which is then stored in the database (see {@link AdminCredentials}).
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    /** At most this many e-mails per window, to protect the inbox from abuse. */
    static final int MAX_REQUESTS_PER_WINDOW = 3;
    static final Duration REQUEST_WINDOW = Duration.ofMinutes(15);

    private final TokenRedefinicaoSenhaRepository tokenRepository;
    private final AdminCredentials adminCredentials;
    private final PasswordResetMailer mailer;
    private final Duration validity;
    private final String frontendUrl;
    private final List<String> allowedOrigins;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Deque<Instant> recentRequests = new ArrayDeque<>();

    @Autowired
    public PasswordResetService(TokenRedefinicaoSenhaRepository tokenRepository,
                                AdminCredentials adminCredentials,
                                PasswordResetMailer mailer,
                                @Value("${app.auth.reset.token-minutes}") long tokenMinutes,
                                @Value("${app.frontend.url:}") String frontendUrl,
                                @Value("${app.cors.allowed-origins}") String allowedOrigins) {
        this(tokenRepository, adminCredentials, mailer, Duration.ofMinutes(tokenMinutes), frontendUrl,
                allowedOrigins, Clock.systemDefaultZone());
    }

    PasswordResetService(TokenRedefinicaoSenhaRepository tokenRepository,
                         AdminCredentials adminCredentials,
                         PasswordResetMailer mailer,
                         Duration validity,
                         String frontendUrl,
                         String allowedOrigins,
                         Clock clock) {
        this.tokenRepository = tokenRepository;
        this.adminCredentials = adminCredentials;
        this.mailer = mailer;
        this.validity = validity;
        this.frontendUrl = frontendUrl.trim();
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        this.clock = clock;
    }

    /**
     * Base URL of the reset link: {@code FRONTEND_URL} when set, otherwise the
     * request's Origin (only if it is one of the CORS origins), otherwise the
     * first CORS origin.
     */
    public String resolveBaseUrl(String origin) {
        if (!frontendUrl.isBlank()) {
            return stripSlash(frontendUrl);
        }
        if (origin != null && allowedOrigins.contains(origin.trim())) {
            return stripSlash(origin.trim());
        }
        return allowedOrigins.isEmpty() ? "" : stripSlash(allowedOrigins.get(0));
    }

    /** Creates a fresh token (invalidating pending ones) and e-mails the link. */
    @Transactional
    public void solicitar(String baseUrl) {
        if (!mailer.isConfigured()) {
            throw new BusinessRuleException(
                    "Envio de e-mail não configurado no servidor (MAIL_HOST, MAIL_USERNAME, MAIL_PASSWORD).");
        }
        if (!allowRequest()) {
            throw new BusinessRuleException("Muitas solicitações. Aguarde alguns minutos e tente de novo.");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        tokenRepository.findByUsadoEmIsNull().forEach(t -> t.setUsadoEm(now));

        String token = newToken();
        tokenRepository.save(TokenRedefinicaoSenha.builder()
                .tokenHash(hash(token))
                .expiraEm(now.plus(validity))
                .build());

        mailer.sendResetLink(baseUrl + "/redefinir-senha?token=" + token, validity);
    }

    /** Validates the token and stores the new password. */
    @Transactional
    public void redefinir(String token, String novaSenha) {
        LocalDateTime now = LocalDateTime.now(clock);
        TokenRedefinicaoSenha stored = tokenRepository.findByTokenHash(hash(token == null ? "" : token.trim()))
                .filter(t -> t.isUsable(now))
                .orElseThrow(() -> new BusinessRuleException("Link inválido ou expirado. Peça um novo na tela de login."));

        adminCredentials.definirSenha(novaSenha);
        stored.setUsadoEm(now);
        log.info("Senha redefinida por link de e-mail.");
    }

    private synchronized boolean allowRequest() {
        Instant now = clock.instant();
        Instant windowStart = now.minus(REQUEST_WINDOW);
        while (!recentRequests.isEmpty() && recentRequests.peekFirst().isBefore(windowStart)) {
            recentRequests.pollFirst();
        }
        if (recentRequests.size() >= MAX_REQUESTS_PER_WINDOW) {
            return false;
        }
        recentRequests.addLast(now);
        return true;
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String stripSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
