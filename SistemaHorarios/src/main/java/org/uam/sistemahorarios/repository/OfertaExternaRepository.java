package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.OfertaExterna;

public interface OfertaExternaRepository extends JpaRepository<OfertaExterna, UUID> {
    List<OfertaExterna> findByPeriodoAcademicoIdAndCarreraIdOrderByMateriaAsc(UUID periodoId, UUID carreraId);

    List<OfertaExterna> findByCarreraId(UUID carreraId);

    boolean existsByPeriodoAcademicoId(UUID periodoId);
}
