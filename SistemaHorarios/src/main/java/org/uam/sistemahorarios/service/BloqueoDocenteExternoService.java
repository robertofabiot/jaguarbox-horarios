package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.BloqueoDocenteExternoRequest;
import org.uam.sistemahorarios.entity.BloqueoDocenteExterno;
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.BloqueoDocenteExternoRepository;
import org.uam.sistemahorarios.repository.DocenteRepository;

@Service
@RequiredArgsConstructor
public class BloqueoDocenteExternoService {
    private final BloqueoDocenteExternoRepository repository;
    private final DocenteRepository docenteRepository;
    private final ReferenciaService referenciaService;

    public List<BloqueoDocenteExterno> listar(UUID docenteId) {
        if (docenteId == null) {
            return repository.findAll();
        }
        return repository.findByDocenteId(docenteId);
    }

    public BloqueoDocenteExterno obtener(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("BloqueoDocenteExterno no encontrado: " + id));
    }

    @Transactional
    public BloqueoDocenteExterno crear(BloqueoDocenteExternoRequest request) {
        BloqueoDocenteExterno bloqueo = new BloqueoDocenteExterno();
        aplicar(bloqueo, request);
        return repository.save(bloqueo);
    }

    @Transactional
    public BloqueoDocenteExterno actualizar(UUID id, BloqueoDocenteExternoRequest request) {
        BloqueoDocenteExterno bloqueo = obtener(id);
        aplicar(bloqueo, request);
        return repository.save(bloqueo);
    }

    public void eliminar(UUID id) {
        repository.delete(obtener(id));
    }

    private void aplicar(BloqueoDocenteExterno bloqueo, BloqueoDocenteExternoRequest request) {
        Docente docente = referenciaService.obtener(docenteRepository, request.docenteId(), "Docente");
        bloqueo.setDocente(docente);
        bloqueo.setDiaSemana(request.diaSemana());
        bloqueo.setHoraInicio(request.horaInicio());
        bloqueo.setHoraFin(request.horaFin());
        bloqueo.setCarreraOrigen(request.carreraOrigen());
        bloqueo.setObservacion(request.observacion());
    }
}
