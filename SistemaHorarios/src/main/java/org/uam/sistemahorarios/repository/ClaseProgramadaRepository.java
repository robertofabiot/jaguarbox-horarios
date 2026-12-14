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
            "horarioVersion.periodoAcademico",
            "horarioVersion.carrera"
    })
    List<ClaseProgramada> findDistinctByHorarioVersionId(UUID horarioVersionId);

    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico",
            "horarioVersion.carrera"
    })
    List<ClaseProgramada> findDistinctByHorarioVersionIdAndDocenteId(UUID horarioVersionId, UUID docenteId);

    /** Clases de otras carreras dueñas que la carrera también toma, en cualquier versión del período. */
    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico",
            "horarioVersion.carrera"
    })
    @Query("select distinct c from ClaseProgramada c join c.carreras k"
            + " where k.id = :carreraId and c.horarioVersion.periodoAcademico.id = :periodoId"
            + " and c.horarioVersion.carrera.id <> :carreraId")
    List<ClaseProgramada> compartidasConCarrera(@Param("carreraId") UUID carreraId, @Param("periodoId") UUID periodoId);

    /** Todas las clases de un docente en el período, en cualquier versión. */
    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico",
            "horarioVersion.carrera"
    })
    @Query("select distinct c from ClaseProgramada c"
            + " where c.docente.id = :docenteId and c.horarioVersion.periodoAcademico.id = :periodoId")
    List<ClaseProgramada> delDocenteEnPeriodo(@Param("docenteId") UUID docenteId, @Param("periodoId") UUID periodoId);

    /** Todas las clases de una materia, de cualquier carrera, versión y período. */
    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico",
            "horarioVersion.carrera"
    })
    List<ClaseProgramada> findDistinctByMateriaId(UUID materiaId);

    /** Las clases que una carrera-semestre ve: las suyas y las compartidas que solo toma. */
    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico",
            "horarioVersion.carrera"
    })
    List<ClaseProgramada> findDistinctByCarrerasId(UUID carreraId);

    // Cuentan solo clases activas: las borradas quedan fuera por el borrado lógico.
    long countByHorarioVersionId(UUID horarioVersionId);

    long countByDocenteId(UUID docenteId);

    @Query("select distinct d.id from ClaseProgramada c join c.docente d")
    List<UUID> idsDeDocentesConClases();

    @Query("select distinct d.id from ClaseProgramada c join c.docente d join c.carreras ca"
            + " where lower(ca.codigo) = lower(:codigo)")
    List<UUID> idsDeDocentesDeCarrera(@Param("codigo") String codigoCarrera);

    @Query("select distinct d.id from ClaseProgramada c join c.docente d join c.carreras ca"
            + " where ca.facultad.id = :facultadId")
    List<UUID> idsDeDocentesDeFacultad(@Param("facultadId") UUID facultadId);
}
