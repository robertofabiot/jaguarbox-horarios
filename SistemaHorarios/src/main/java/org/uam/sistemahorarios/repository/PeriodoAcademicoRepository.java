package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.PeriodoAcademico;

public interface PeriodoAcademicoRepository extends JpaRepository<PeriodoAcademico, UUID> {
    List<PeriodoAcademico> findAllByOrderByFechaInicioDesc();
    Optional<PeriodoAcademico> findFirstByOrderByFechaInicioDesc();
    boolean existsByAnioAndSemestre(Integer anio, Integer semestre);
}
