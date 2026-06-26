package org.uam.sistemahorarios.service;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;

@Service
public class ReferenciaService {

    public UUID uuid(String valor) {
        try {
            return UUID.fromString(valor);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("UUID invalido: " + valor);
        }
    }

    public <T> T obtener(JpaRepository<T, UUID> repository, String id, String nombreRecurso) {
        UUID uuid = uuid(id);
        return repository.findById(uuid)
                .orElseThrow(() -> new RecursoNoEncontradoException(nombreRecurso + " no encontrado: " + id));
    }
}
