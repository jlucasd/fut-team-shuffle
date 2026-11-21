package com.gavioesfc.sorteio.security;

import com.gavioesfc.sorteio.model.entity.CredencialAdmin;
import com.gavioesfc.sorteio.repository.CredencialAdminRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * The single admin login. The username comes from {@code ADMIN_USERNAME}. The
 * password is, in order of precedence: the one defined through "Esqueci minha
 * senha" (stored hashed in the database), {@code ADMIN_PASSWORD_HASH} (BCrypt)
 * or {@code ADMIN_PASSWORD}. With no password configured anywhere every login
 * is rejected (fail closed).
 */
@Component
public class AdminCredentials {

    private static final Logger log = LoggerFactory.getLogger(AdminCredentials.class);

    private final String username;
    private final String password;
    private final String passwordHash;
    private final CredencialAdminRepository repository;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Autowired
    public AdminCredentials(@Value("${app.auth.username}") String username,
                            @Value("${app.auth.password:}") String password,
                            @Value("${app.auth.password-hash:}") String passwordHash,
                            CredencialAdminRepository repository) {
        this.username = username;
        this.password = password;
        this.passwordHash = passwordHash;
        this.repository = repository;
    }

    /** Environment-only credentials (no database); used by unit tests. */
    AdminCredentials(String username, String password, String passwordHash) {
        this(username, password, passwordHash, null);
    }

    @PostConstruct
    void warnIfUnconfigured() {
        if (password.isBlank() && passwordHash.isBlank()) {
            log.warn("Nenhuma senha no ambiente (ADMIN_PASSWORD / ADMIN_PASSWORD_HASH): "
                    + "o login só funciona com a senha definida por \"Esqueci minha senha\".");
        }
    }

    public String getUsername() {
        return username;
    }

    public boolean matches(String rawUsername, String rawPassword) {
        if (rawUsername == null || rawPassword == null) {
            return false;
        }
        boolean userOk = constantTimeEquals(username, rawUsername);
        boolean passwordOk;
        String storedHash = storedHash();
        if (storedHash != null) {
            passwordOk = encoder.matches(rawPassword, storedHash);
        } else if (!passwordHash.isBlank()) {
            passwordOk = encoder.matches(rawPassword, passwordHash);
        } else if (!password.isBlank()) {
            passwordOk = constantTimeEquals(password, rawPassword);
        } else {
            passwordOk = false;
        }
        return userOk && passwordOk;
    }

    /** Stores a new password (BCrypt); from now on it is the only one accepted. */
    public void definirSenha(String novaSenha) {
        if (repository == null) {
            throw new IllegalStateException("Sem banco de dados para guardar a senha");
        }
        CredencialAdmin credencial = repository.findFirstByOrderByIdAsc().orElseGet(CredencialAdmin::new);
        credencial.setSenhaHash(encoder.encode(novaSenha));
        repository.save(credencial);
        log.info("Senha do admin redefinida.");
    }

    private String storedHash() {
        if (repository == null) {
            return null;
        }
        return repository.findFirstByOrderByIdAsc().map(CredencialAdmin::getSenhaHash).orElse(null);
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
}
