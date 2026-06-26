package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.Docente;

public interface DocenteRepository extends JpaRepository<Docente, UUID> {
    List<Docente> findByActivoTrueOrderByApellidosAscNombresAsc();
    Optional<Docente> findByCorreoInstitucionalIgnoreCase(String correoInstitucional);
}
