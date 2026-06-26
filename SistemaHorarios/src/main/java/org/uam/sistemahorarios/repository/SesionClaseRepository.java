package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.DiaSemana;

public interface SesionClaseRepository extends JpaRepository<SesionClase, UUID> {
    List<SesionClase> findByClaseProgramadaId(UUID claseProgramadaId);
    List<SesionClase> findByDiaSemana(DiaSemana diaSemana);
}
