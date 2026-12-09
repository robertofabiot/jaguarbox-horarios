package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.HorarioVersionRequest;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.EstadoVersion;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;
import org.uam.sistemahorarios.repository.UsuarioRepository;

@Service
@RequiredArgsConstructor
public class HorarioVersionService {
    private final HorarioVersionRepository horarioVersionRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final UsuarioRepository usuarioRepository;
    private final PeriodoAcademicoRepository periodoAcademicoRepository;
    private final ReferenciaService referenciaService;
    private final UsuarioActualService usuarioActualService;

    public List<HorarioVersion> listar(UUID periodoId) {
        if (periodoId == null) {
            return horarioVersionRepository.findAll();
        }
        return horarioVersionRepository.findByPeriodoAcademicoIdOrderByNumeroVersionDesc(periodoId);
    }

    public HorarioVersion obtener(UUID id) {
        return horarioVersionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("HorarioVersion no encontrada: " + id));
    }

    @Transactional
    public HorarioVersion crear(HorarioVersionRequest request) {
        HorarioVersion version = new HorarioVersion();
        Usuario creador = actor(request.usuarioId())
                .orElseThrow(() -> new IllegalArgumentException("Indica usuarioId o inicia sesión para crear una versión."));
        version.setUsuario(creador);
        version.setModificadoPor(creador);
        aplicar(version, request);
        if (version.getNumeroVersion() == null) {
            int ultima = horarioVersionRepository.obtenerUltimoNumeroVersion(version.getPeriodoAcademico().getId());
            version.setNumeroVersion(ultima + 1);
        }
        return horarioVersionRepository.save(version);
    }

    @Transactional
    public HorarioVersion actualizar(UUID id, HorarioVersionRequest request) {
        HorarioVersion version = obtener(id);
        aplicar(version, request);
        actor(request.usuarioId()).ifPresent(version::setModificadoPor);
        return horarioVersionRepository.save(version);
    }

    @Transactional
    public HorarioVersion cerrar(UUID id) {
        HorarioVersion version = obtener(id);
        version.cerrarVersion();
        actor(null).ifPresent(version::setModificadoPor);
        return horarioVersionRepository.save(version);
    }

    @Transactional
    public HorarioVersion duplicar(UUID id, String observaciones) {
        HorarioVersion origen = obtener(id);
        int ultima = horarioVersionRepository.obtenerUltimoNumeroVersion(origen.getPeriodoAcademico().getId());
        HorarioVersion nueva = origen.crearNuevaVersion();
        nueva.setNumeroVersion(ultima + 1);
        // Sin sesión (seguridad apagada) la copia queda a nombre del creador del origen.
        Usuario creador = actor(null).orElse(origen.getUsuario());
        nueva.setUsuario(creador);
        nueva.setModificadoPor(creador);
        if (observaciones != null && !observaciones.isBlank()) {
            nueva.setObservaciones(observaciones);
        }
        nueva = horarioVersionRepository.save(nueva);

        List<ClaseProgramada> clases = claseProgramadaRepository.findDistinctByHorarioVersionId(origen.getId());
        for (ClaseProgramada clase : clases) {
            ClaseProgramada copia = new ClaseProgramada();
            copia.setHorarioVersion(nueva);
            copia.setDocente(clase.getDocente());
            copia.setMateria(clase.getMateria());
            copia.setCarreras(new java.util.HashSet<>(clase.getCarreras()));
            copia.setNumeroGrupo(clase.getNumeroGrupo());
            copia.setModalidadAsignada(clase.getModalidadAsignada());
            copia.setBloqueada(clase.getBloqueada());
            copia.setObservaciones(clase.getObservaciones());
            copia.setEstado(clase.getEstado());
            copia.setAmbiente(clase.getAmbiente());
            copia.setCreadoPor(clase.getCreadoPor());
            for (SesionClase sesion : clase.getSesiones()) {
                SesionClase sesionCopia = new SesionClase();
                sesionCopia.setDiaSemana(sesion.getDiaSemana());
                sesionCopia.setHoraInicio(sesion.getHoraInicio());
                sesionCopia.setHoraFin(sesion.getHoraFin());
                copia.agregarSesion(sesionCopia);
            }
            claseProgramadaRepository.save(copia);
        }
        return nueva;
    }

    public void eliminar(UUID id) {
        horarioVersionRepository.delete(obtener(id));
    }

    /**
     * Quien hace el cambio: el usuario de la sesión. Sin sesión (seguridad apagada), el usuarioId
     * que mande el cliente, si lo manda.
     */
    private Optional<Usuario> actor(String usuarioIdSinSesion) {
        Optional<Usuario> sesion = usuarioActualService.obtener()
                .flatMap(usuario -> usuarioRepository.findById(usuario.getId()));
        if (sesion.isPresent() || usuarioIdSinSesion == null || usuarioIdSinSesion.isBlank()) {
            return sesion;
        }
        return Optional.of(referenciaService.obtener(usuarioRepository, usuarioIdSinSesion, "Usuario"));
    }

    /** Aplica los datos de la versión. El creador no cambia: se fija solo al crearla. */
    private void aplicar(HorarioVersion version, HorarioVersionRequest request) {
        PeriodoAcademico periodo = referenciaService.obtener(periodoAcademicoRepository, request.periodoAcademicoId(), "PeriodoAcademico");
        version.setPeriodoAcademico(periodo);
        version.setNumeroVersion(request.numeroVersion());
        version.setEstado(request.estado() == null ? EstadoVersion.BORRADOR : request.estado());
        version.setObservaciones(request.observaciones());
    }
}
