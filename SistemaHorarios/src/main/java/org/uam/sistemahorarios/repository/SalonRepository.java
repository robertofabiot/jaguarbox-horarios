package org.uam.sistemahorarios.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.uam.sistemahorarios.entity.Salon;

public interface SalonRepository extends JpaRepository<Salon, UUID> {
    Optional<Salon> findByCodigoIgnoreCase(String codigo);
}
