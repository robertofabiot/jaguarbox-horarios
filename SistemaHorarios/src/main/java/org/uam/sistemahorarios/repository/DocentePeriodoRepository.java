package org.uam.sistemahorarios.repository;

import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.DocentePeriodo;

public interface DocentePeriodoRepository extends JpaRepository<DocentePeriodo, UUID> {

    boolean existsByDocenteIdAndPeriodoAcademicoId(UUID docenteId, UUID periodoId);

    @Query("select dp.docente.id from DocentePeriodo dp where dp.periodoAcademico.id = :periodoId")
    Set<UUID> idsDeDocentesDelPeriodo(@Param("periodoId") UUID periodoId);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("delete from DocentePeriodo dp where dp.periodoAcademico.id = :periodoId")
    void borrarDelPeriodo(@Param("periodoId") UUID periodoId);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("delete from DocentePeriodo dp where dp.docente.id = :docenteId")
    void borrarDelDocente(@Param("docenteId") UUID docenteId);

    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("delete from DocentePeriodo dp where dp.docente.id = :docenteId and dp.periodoAcademico.id = :periodoId")
    void borrar(@Param("docenteId") UUID docenteId, @Param("periodoId") UUID periodoId);
}
