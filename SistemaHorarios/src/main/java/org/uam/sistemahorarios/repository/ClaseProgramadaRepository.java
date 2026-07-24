package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.ClaseProgramada;

public interface ClaseProgramadaRepository extends JpaRepository<ClaseProgramada, UUID> {
    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico"
    })
    List<ClaseProgramada> findByHorarioVersionId(UUID horarioVersionId);

    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico"
    })
    List<ClaseProgramada> findByHorarioVersionIdAndCarrerasId(UUID horarioVersionId, UUID carreraId);

    @EntityGraph(attributePaths = {
            "sesiones",
            "docente",
            "materia",
            "carreras",
            "horarioVersion",
            "horarioVersion.usuario",
            "horarioVersion.periodoAcademico"
    })
    List<ClaseProgramada> findByHorarioVersionIdAndDocenteId(UUID horarioVersionId, UUID docenteId);
}
