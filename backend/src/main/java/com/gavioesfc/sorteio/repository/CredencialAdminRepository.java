package com.gavioesfc.sorteio.repository;

import com.gavioesfc.sorteio.model.entity.CredencialAdmin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CredencialAdminRepository extends JpaRepository<CredencialAdmin, Long> {

    Optional<CredencialAdmin> findFirstByOrderByIdAsc();
}
