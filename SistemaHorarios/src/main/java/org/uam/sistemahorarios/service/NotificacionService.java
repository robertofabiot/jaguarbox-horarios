package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.Notificacion;
import org.uam.sistemahorarios.repository.NotificacionRepository;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;

@Service
@RequiredArgsConstructor
public class NotificacionService {

    private final NotificacionRepository notificacionRepository;

    public List<Notificacion> listarTodas() {
        return notificacionRepository.findAllByOrderByFechaCreacionDesc();
    }

    @Transactional
    public void marcarComoLeida(UUID id) {
        Notificacion notificacion = notificacionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Notificacion no encontrada: " + id));
        notificacion.setLeida(true);
        notificacionRepository.save(notificacion);
    }
}
