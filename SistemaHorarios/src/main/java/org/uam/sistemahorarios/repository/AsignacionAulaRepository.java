package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.AsignacionAula;

public interface AsignacionAulaRepository extends JpaRepository<AsignacionAula, UUID> {
    List<AsignacionAula> findBySesionClaseId(UUID sesionClaseId);
}
