package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.Materia;

public interface MateriaRepository extends JpaRepository<Materia, UUID> {
    Optional<Materia> findByCodigoIgnoreCase(String codigo);
    List<Materia> findByNivelAcademicoOrderByNombreAsc(Integer nivelAcademico);
    List<Materia> findDistinctByCarrerasIdOrderByNombreAsc(UUID carreraId);
    List<Materia> findDistinctByCarrerasId(UUID carreraId);
}
