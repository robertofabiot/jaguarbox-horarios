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

    /**
     * Cuenta también las versiones borradas: siguen en la tabla (borrado lógico) y la restricción
     * única de período, carrera y número las incluye, así que su número no se vuelve a usar.
     */
    @Query(value = "select coalesce(max(numero_version), 0) from horario_versiones"
            + " where periodo_academico_id = :periodoId and carrera_id = :carreraId",
            nativeQuery = true)
    int obtenerUltimoNumeroVersion(@Param("periodoId") UUID periodoId, @Param("carreraId") UUID carreraId);

    long countByPeriodoAcademicoIdAndCarreraId(UUID periodoId, UUID carreraId);

    long countByPeriodoAcademicoId(UUID periodoId);

    /** La versión vigente: la de número más alto, en cualquier estado, sin contar las borradas. */
    Optional<HorarioVersion> findFirstByPeriodoAcademicoIdAndCarreraIdOrderByNumeroVersionDesc(UUID periodoId, UUID carreraId);

    List<HorarioVersion> findByCarreraId(UUID carreraId);
}
