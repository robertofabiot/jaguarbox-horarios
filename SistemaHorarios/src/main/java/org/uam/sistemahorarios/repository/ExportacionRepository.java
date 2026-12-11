package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.Exportacion;

public interface ExportacionRepository extends JpaRepository<Exportacion, UUID> {
    List<Exportacion> findByHorarioVersionIdOrderByFechaCreacionDesc(UUID horarioVersionId);

    boolean existsByHorarioVersionId(UUID horarioVersionId);
}
