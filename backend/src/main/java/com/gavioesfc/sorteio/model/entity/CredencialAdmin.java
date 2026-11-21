package com.gavioesfc.sorteio.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Admin password defined through "Esqueci minha senha" (BCrypt). Single row;
 * when present it takes precedence over the password from the environment.
 */
@Entity
@Table(name = "credencial_admin")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CredencialAdmin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String senhaHash;

    private LocalDateTime atualizadaEm;

    @PrePersist
    @PreUpdate
    protected void touch() {
        this.atualizadaEm = LocalDateTime.now();
    }
}
