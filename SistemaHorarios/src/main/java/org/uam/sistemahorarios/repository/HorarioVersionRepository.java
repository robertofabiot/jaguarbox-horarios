package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.uam.sistemahorarios.entity.HorarioVersion;

public interface HorarioVersionRepository extends JpaRepository<HorarioVersion, UUID> {
    List<HorarioVersion> findByPeriodoAcademicoIdOrderByNumeroVersionDesc(UUID periodoAcademicoId);

    @Query("select coalesce(max(h.numeroVersion), 0) from HorarioVersion h where h.periodoAcademico.id = :periodoId")
    int obtenerUltimoNumeroVersion(@Param("periodoId") UUID periodoId);

    Optional<HorarioVersion> findByPeriodoAcademicoIdAndNumeroVersion(UUID periodoAcademicoId, Integer numeroVersion);
}
