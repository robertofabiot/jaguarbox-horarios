package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.uam.sistemahorarios.entity.ClaseProgramada;

public interface ClaseProgramadaRepository extends JpaRepository<ClaseProgramada, UUID> {
    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico"
    })
    List<ClaseProgramada> findDistinctByHorarioVersionId(UUID horarioVersionId);

    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico"
    })
    List<ClaseProgramada> findDistinctByHorarioVersionIdAndCarrerasId(UUID horarioVersionId, UUID carreraId);

    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico"
    })
    List<ClaseProgramada> findDistinctByHorarioVersionIdAndDocenteId(UUID horarioVersionId, UUID docenteId);

    // Cuentan solo clases activas: las borradas quedan fuera por el borrado lógico.
    long countByMateriaId(UUID materiaId);

    long countByDocenteId(UUID docenteId);

    long countByCarrerasId(UUID carreraId);

    @Query("select distinct d.id from ClaseProgramada c join c.docente d")
    List<UUID> idsDeDocentesConClases();

    @Query("select distinct d.id from ClaseProgramada c join c.docente d join c.carreras ca"
            + " where lower(ca.codigo) = lower(:codigo)")
    List<UUID> idsDeDocentesDeCarrera(@Param("codigo") String codigoCarrera);

    @Query("select distinct d.id from ClaseProgramada c join c.docente d join c.carreras ca"
            + " where ca.facultad.id = :facultadId")
    List<UUID> idsDeDocentesDeFacultad(@Param("facultadId") UUID facultadId);
}
