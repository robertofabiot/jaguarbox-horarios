package org.uam.sistemahorarios.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.uam.sistemahorarios.entity.Notificacion;
import java.util.UUID;
import java.util.List;

@Repository
public interface NotificacionRepository extends JpaRepository<Notificacion, UUID> {
    List<Notificacion> findAllByOrderByFechaCreacionDesc();
    boolean existsByMensajeAndLeidaFalse(String mensaje);
}
