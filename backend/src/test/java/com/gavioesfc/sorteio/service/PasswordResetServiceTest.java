package com.gavioesfc.sorteio.service;

import com.gavioesfc.sorteio.exception.BusinessRuleException;
import com.gavioesfc.sorteio.model.entity.TokenRedefinicaoSenha;
import com.gavioesfc.sorteio.repository.TokenRedefinicaoSenhaRepository;
import com.gavioesfc.sorteio.security.AdminCredentials;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final Instant NOW = Instant.parse("2026-11-21T15:00:00Z");
    private static final String FRONT = "https://fut-team-shuffle-gules.vercel.app";

    @Mock
    private TokenRedefinicaoSenhaRepository tokenRepository;

    @Mock
    private AdminCredentials adminCredentials;

    @Mock
    private PasswordResetMailer mailer;

    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        service = serviceAt(NOW);
    }

    private PasswordResetService serviceAt(Instant instant) {
        return new PasswordResetService(tokenRepository, adminCredentials, mailer, Duration.ofMinutes(30), "",
                "http://localhost:5173," + FRONT, Clock.fixed(instant, ZONE));
    }

    private String requestAndCaptureToken() {
        when(mailer.isConfigured()).thenReturn(true);
        service.solicitar(FRONT);
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendResetLink(link.capture(), any());
        assertThat(link.getValue()).startsWith(FRONT + "/redefinir-senha?token=");
        return link.getValue().substring(link.getValue().indexOf("token=") + 6);
    }

    @Test
    void emailsAOneTimeLinkAndStoresOnlyTheTokenHash() {
        String token = requestAndCaptureToken();

        ArgumentCaptor<TokenRedefinicaoSenha> saved = ArgumentCaptor.forClass(TokenRedefinicaoSenha.class);
        verify(tokenRepository).save(saved.capture());
        assertThat(saved.getValue().getTokenHash()).isEqualTo(PasswordResetService.hash(token)).isNotEqualTo(token);
        assertThat(saved.getValue().getExpiraEm()).isEqualTo(LocalDateTime.ofInstant(NOW, ZONE).plusMinutes(30));
        assertThat(token).hasSizeGreaterThanOrEqualTo(43);
    }

    @Test
    void requestingAgainInvalidatesThePendingToken() {
        TokenRedefinicaoSenha pending = TokenRedefinicaoSenha.builder().tokenHash("x")
                .expiraEm(LocalDateTime.ofInstant(NOW, ZONE).plusMinutes(10)).build();
        when(tokenRepository.findByUsadoEmIsNull()).thenReturn(List.of(pending));

        requestAndCaptureToken();

        assertThat(pending.getUsadoEm()).isNotNull();
    }

    @Test
    void refusesWhenEmailIsNotConfigured() {
        when(mailer.isConfigured()).thenReturn(false);

        assertThatThrownBy(() -> service.solicitar(FRONT))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("MAIL_HOST");
        verify(tokenRepository, never()).save(any());
    }

    @Test
    void limitsTheNumberOfEmailsPerWindow() {
        when(mailer.isConfigured()).thenReturn(true);
        for (int i = 0; i < PasswordResetService.MAX_REQUESTS_PER_WINDOW; i++) {
            service.solicitar(FRONT);
        }

        assertThatThrownBy(() -> service.solicitar(FRONT))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Muitas solicitações");
        verify(mailer, times(PasswordResetService.MAX_REQUESTS_PER_WINDOW)).sendResetLink(anyString(), any());
    }

    @Test
    void validTokenSetsTheNewPasswordAndIsConsumed() {
        TokenRedefinicaoSenha stored = TokenRedefinicaoSenha.builder().tokenHash(PasswordResetService.hash("abc"))
                .expiraEm(LocalDateTime.ofInstant(NOW, ZONE).plusMinutes(5)).build();
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("abc"))).thenReturn(Optional.of(stored));

        service.redefinir("abc", "nova-senha-forte");

        verify(adminCredentials).definirSenha("nova-senha-forte");
        assertThat(stored.getUsadoEm()).isNotNull();
    }

    @Test
    void rejectsExpiredUsedAndUnknownTokens() {
        TokenRedefinicaoSenha expired = TokenRedefinicaoSenha.builder().tokenHash(PasswordResetService.hash("old"))
                .expiraEm(LocalDateTime.ofInstant(NOW, ZONE).minusMinutes(1)).build();
        TokenRedefinicaoSenha used = TokenRedefinicaoSenha.builder().tokenHash(PasswordResetService.hash("used"))
                .expiraEm(LocalDateTime.ofInstant(NOW, ZONE).plusMinutes(5))
                .usadoEm(LocalDateTime.ofInstant(NOW, ZONE).minusMinutes(1)).build();
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("old"))).thenReturn(Optional.of(expired));
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("used"))).thenReturn(Optional.of(used));
        when(tokenRepository.findByTokenHash(PasswordResetService.hash("nope"))).thenReturn(Optional.empty());

        for (String token : List.of("old", "used", "nope")) {
            assertThatThrownBy(() -> service.redefinir(token, "nova-senha-forte"))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("inválido ou expirado");
        }
        verify(adminCredentials, never()).definirSenha(anyString());
    }

    @Test
    void linkBaseUrlPrefersConfiguredFrontendThenAllowedOrigin() {
        assertThat(service.resolveBaseUrl(FRONT)).isEqualTo(FRONT);
        assertThat(service.resolveBaseUrl("https://malicioso.example")).isEqualTo("http://localhost:5173");
        assertThat(service.resolveBaseUrl(null)).isEqualTo("http://localhost:5173");

        PasswordResetService fixed = new PasswordResetService(tokenRepository, adminCredentials, mailer,
                Duration.ofMinutes(30), FRONT + "/", "http://localhost:5173", Clock.fixed(NOW, ZONE));
        assertThat(fixed.resolveBaseUrl("https://malicioso.example")).isEqualTo(FRONT);
    }
}
