package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.ClaseProgramadaRequest;
import org.uam.sistemahorarios.dto.SesionClaseRequest;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.entity.Grupo;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.DocenteRepository;
import org.uam.sistemahorarios.repository.GrupoRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.uam.sistemahorarios.repository.MateriaRepository;

@Service
@RequiredArgsConstructor
public class ClaseProgramadaService {
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final HorarioVersionRepository horarioVersionRepository;
    private final DocenteRepository docenteRepository;
    private final MateriaRepository materiaRepository;
    private final GrupoRepository grupoRepository;
    private final ReferenciaService referenciaService;
    private final ValidadorHorarioService validadorHorarioService;

    public List<ClaseProgramada> listar(UUID horarioVersionId, UUID grupoId) {
        if (horarioVersionId != null && grupoId != null) {
            return claseProgramadaRepository.findByHorarioVersionIdAndGrupoId(horarioVersionId, grupoId);
        }
        if (horarioVersionId != null) {
            return claseProgramadaRepository.findByHorarioVersionId(horarioVersionId);
        }
        return claseProgramadaRepository.findAll();
    }

    public ClaseProgramada obtener(UUID id) {
        return claseProgramadaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("ClaseProgramada no encontrada: " + id));
    }

    public ValidacionResultado validar(ClaseProgramadaRequest request, UUID claseExistenteId) {
        ClaseProgramada candidata = construir(request);
        return validadorHorarioService.validarAsignacion(candidata, claseExistenteId);
    }

    @Transactional
    public ClaseProgramada crear(ClaseProgramadaRequest request) {
        ClaseProgramada clase = construir(request);
        ValidacionResultado resultado = validadorHorarioService.validarAsignacion(clase, null);
        if (!resultado.valido()) {
            throw new ReglaHorarioException(resultado.mensajes());
        }
        return claseProgramadaRepository.save(clase);
    }

    @Transactional
    public ClaseProgramada actualizar(UUID id, ClaseProgramadaRequest request) {
        ClaseProgramada existente = obtener(id);
        if (Boolean.TRUE.equals(existente.getBloqueada()) && !Boolean.TRUE.equals(request.bloqueada())) {
            throw new IllegalArgumentException("No se puede desbloquear una clase bloqueada desde este endpoint.");
        }
        ClaseProgramada actualizada = construir(request);
        actualizada.setId(existente.getId());
        ValidacionResultado resultado = validadorHorarioService.validarAsignacion(actualizada, id);
        if (!resultado.valido()) {
            throw new ReglaHorarioException(resultado.mensajes());
        }

        existente.setHorarioVersion(actualizada.getHorarioVersion());
        existente.setDocente(actualizada.getDocente());
        existente.setMateria(actualizada.getMateria());
        existente.setGrupo(actualizada.getGrupo());
        existente.setModalidadAsignada(actualizada.getModalidadAsignada());
        existente.setBloqueada(actualizada.getBloqueada());
        existente.setObservaciones(actualizada.getObservaciones());
        existente.reemplazarSesiones(actualizada.getSesiones());
        return claseProgramadaRepository.save(existente);
    }

    public void eliminar(UUID id) {
        ClaseProgramada clase = obtener(id);
        if (Boolean.TRUE.equals(clase.getBloqueada())) {
            throw new IllegalArgumentException("No se puede eliminar una clase bloqueada.");
        }
        claseProgramadaRepository.delete(clase);
    }

    private ClaseProgramada construir(ClaseProgramadaRequest request) {
        HorarioVersion version = referenciaService.obtener(horarioVersionRepository, request.horarioVersionId(), "HorarioVersion");
        Docente docente = referenciaService.obtener(docenteRepository, request.docenteId(), "Docente");
        Materia materia = referenciaService.obtener(materiaRepository, request.materiaId(), "Materia");
        Grupo grupo = referenciaService.obtener(grupoRepository, request.grupoId(), "Grupo");

        ClaseProgramada clase = new ClaseProgramada();
        clase.setHorarioVersion(version);
        clase.setDocente(docente);
        clase.setMateria(materia);
        clase.setGrupo(grupo);
        clase.setModalidadAsignada(request.modalidadAsignada());
        clase.setBloqueada(request.bloqueada() == null ? false : request.bloqueada());
        clase.setObservaciones(request.observaciones());
        for (SesionClaseRequest sesionRequest : request.sesiones()) {
            SesionClase sesion = new SesionClase();
            sesion.setDiaSemana(sesionRequest.diaSemana());
            sesion.setHoraInicio(sesionRequest.horaInicio());
            sesion.setHoraFin(sesionRequest.horaFin());
            clase.agregarSesion(sesion);
        }
        return clase;
    }
}
