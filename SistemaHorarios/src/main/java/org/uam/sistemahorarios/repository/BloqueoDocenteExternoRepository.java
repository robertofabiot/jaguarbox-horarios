package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.BloqueoDocenteExterno;

public interface BloqueoDocenteExternoRepository extends JpaRepository<BloqueoDocenteExterno, UUID> {
    List<BloqueoDocenteExterno> findByDocenteId(UUID docenteId);
}
