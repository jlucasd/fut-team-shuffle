package com.gavioesfc.sorteio.repository;

import com.gavioesfc.sorteio.model.entity.TokenRedefinicaoSenha;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TokenRedefinicaoSenhaRepository extends JpaRepository<TokenRedefinicaoSenha, Long> {

    Optional<TokenRedefinicaoSenha> findByTokenHash(String tokenHash);

    List<TokenRedefinicaoSenha> findByUsadoEmIsNull();
}
