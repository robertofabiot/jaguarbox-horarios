package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.GrupoRequest;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.Grupo;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.GrupoRepository;

@Service
@RequiredArgsConstructor
public class GrupoService {
    private final GrupoRepository grupoRepository;
    private final CarreraRepository carreraRepository;
    private final ReferenciaService referenciaService;

    public List<Grupo> listar() {
        return grupoRepository.findAll();
    }

    public Grupo obtener(UUID id) {
        return grupoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Grupo no encontrado: " + id));
    }

    @Transactional
    public Grupo crear(GrupoRequest request) {
        Grupo grupo = new Grupo();
        aplicar(grupo, request);
        return grupoRepository.save(grupo);
    }

    @Transactional
    public Grupo actualizar(UUID id, GrupoRequest request) {
        Grupo grupo = obtener(id);
        aplicar(grupo, request);
        return grupoRepository.save(grupo);
    }

    public void eliminar(UUID id) {
        grupoRepository.delete(obtener(id));
    }

    private void aplicar(Grupo grupo, GrupoRequest request) {
        Carrera carrera = referenciaService.obtener(carreraRepository, request.carreraId(), "Carrera");
        grupo.setCodigo(request.codigo());
        grupo.setCarrera(carrera);
        grupo.setNivelAcademico(request.nivelAcademico());
        grupo.setTurnoPreferido(request.turnoPreferido());
        grupo.setCantidadEstudiantes(request.cantidadEstudiantes() == null ? 0 : request.cantidadEstudiantes());
        grupo.setActivo(request.activo() == null ? true : request.activo());
    }
}
