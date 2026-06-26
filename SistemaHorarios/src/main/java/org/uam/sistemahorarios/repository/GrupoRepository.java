package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.Grupo;

public interface GrupoRepository extends JpaRepository<Grupo, UUID> {
    List<Grupo> findByActivoTrueOrderByNivelAcademicoAscCodigoAsc();
    List<Grupo> findByCarreraIdOrderByNivelAcademicoAscCodigoAsc(UUID carreraId);
}
