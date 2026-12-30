package com.pln.backend.repository;

import com.pln.backend.domain.Dossier;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DossierRepository extends JpaRepository<Dossier, UUID> {
    boolean existsByReference(String reference);
}
