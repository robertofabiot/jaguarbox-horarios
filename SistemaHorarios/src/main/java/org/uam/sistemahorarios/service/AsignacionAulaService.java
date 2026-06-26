package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.AsignacionAulaRequest;
import org.uam.sistemahorarios.entity.AsignacionAula;
import org.uam.sistemahorarios.entity.Salon;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.AsignacionAulaRepository;
import org.uam.sistemahorarios.repository.SalonRepository;
import org.uam.sistemahorarios.repository.SesionClaseRepository;

@Service
@RequiredArgsConstructor
public class AsignacionAulaService {
    private final AsignacionAulaRepository repository;
    private final SesionClaseRepository sesionClaseRepository;
    private final SalonRepository salonRepository;
    private final ReferenciaService referenciaService;

    public List<AsignacionAula> listar(UUID sesionClaseId) {
        if (sesionClaseId == null) {
            return repository.findAll();
        }
        return repository.findBySesionClaseId(sesionClaseId);
    }

    public AsignacionAula obtener(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("AsignacionAula no encontrada: " + id));
    }

    @Transactional
    public AsignacionAula crear(AsignacionAulaRequest request) {
        AsignacionAula asignacion = new AsignacionAula();
        aplicar(asignacion, request);
        return repository.save(asignacion);
    }

    @Transactional
    public AsignacionAula actualizar(UUID id, AsignacionAulaRequest request) {
        AsignacionAula asignacion = obtener(id);
        aplicar(asignacion, request);
        return repository.save(asignacion);
    }

    public void eliminar(UUID id) {
        repository.delete(obtener(id));
    }

    private void aplicar(AsignacionAula asignacion, AsignacionAulaRequest request) {
        SesionClase sesion = referenciaService.obtener(sesionClaseRepository, request.sesionClaseId(), "SesionClase");
        Salon salon = referenciaService.obtener(salonRepository, request.salonId(), "Salon");
        asignacion.setSesionClase(sesion);
        asignacion.setSalon(salon);
        asignacion.setEstado(request.estado());
    }
}
