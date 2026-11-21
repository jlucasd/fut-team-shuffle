package com.gavioesfc.sorteio.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One-time, short-lived password reset token. Only its SHA-256 is stored. */
@Entity
@Table(name = "tokens_redefinicao_senha")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TokenRedefinicaoSenha {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private LocalDateTime expiraEm;

    private LocalDateTime usadoEm;

    private LocalDateTime criadoEm;

    @PrePersist
    protected void onCreate() {
        this.criadoEm = LocalDateTime.now();
    }

    public boolean isUsable(LocalDateTime now) {
        return usadoEm == null && now.isBefore(expiraEm);
    }
}
