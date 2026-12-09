package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.Carrera;

public interface CarreraRepository extends JpaRepository<Carrera, UUID> {
    boolean existsByNombreIgnoreCase(String nombre);

    List<Carrera> findByCodigoIgnoreCase(String codigo);
}
