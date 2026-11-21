package com.gavioesfc.sorteio.security;

import com.gavioesfc.sorteio.model.entity.CredencialAdmin;
import com.gavioesfc.sorteio.repository.CredencialAdminRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminCredentialsTest {

    @Test
    void acceptsTheBcryptHashedPassword() {
        String hash = new BCryptPasswordEncoder().encode("segredo-forte");
        AdminCredentials credentials = new AdminCredentials("admin", "", hash);

        assertThat(credentials.matches("admin", "segredo-forte")).isTrue();
        assertThat(credentials.matches("admin", "admin123")).isFalse();
        assertThat(credentials.matches("outro", "segredo-forte")).isFalse();
    }

    @Test
    void acceptsThePlainPasswordWhenNoHashIsSet() {
        AdminCredentials credentials = new AdminCredentials("admin", "segredo-forte", "");

        assertThat(credentials.matches("admin", "segredo-forte")).isTrue();
        assertThat(credentials.matches("admin", "segredo")).isFalse();
    }

    @Test
    void rejectsEveryLoginWhenNoPasswordIsConfigured() {
        AdminCredentials credentials = new AdminCredentials("admin", "", "");

        assertThat(credentials.matches("admin", "")).isFalse();
        assertThat(credentials.matches("admin", "admin123")).isFalse();
        assertThat(credentials.matches(null, null)).isFalse();
    }

    @Test
    void passwordDefinedThroughResetTakesPrecedenceOverTheEnvironment() {
        CredencialAdminRepository repository = mock(CredencialAdminRepository.class);
        String storedHash = new BCryptPasswordEncoder().encode("definida-pelo-email");
        when(repository.findFirstByOrderByIdAsc())
                .thenReturn(Optional.of(CredencialAdmin.builder().senhaHash(storedHash).build()));
        AdminCredentials credentials = new AdminCredentials("admin", "senha-do-render", "", repository);

        assertThat(credentials.matches("admin", "definida-pelo-email")).isTrue();
        assertThat(credentials.matches("admin", "senha-do-render")).isFalse();
    }

    @Test
    void definirSenhaStoresABcryptHash() {
        CredencialAdminRepository repository = mock(CredencialAdminRepository.class);
        when(repository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        AdminCredentials credentials = new AdminCredentials("admin", "", "", repository);

        credentials.definirSenha("nova-senha-forte");

        ArgumentCaptor<CredencialAdmin> saved = ArgumentCaptor.forClass(CredencialAdmin.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getSenhaHash()).startsWith("$2a$").isNotEqualTo("nova-senha-forte");
        assertThat(new BCryptPasswordEncoder().matches("nova-senha-forte", saved.getValue().getSenhaHash())).isTrue();
    }
}
