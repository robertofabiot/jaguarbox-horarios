package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.ClaseProgramadaRequest;
import org.uam.sistemahorarios.dto.SesionClaseRequest;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Docente;

import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.EstadoClase;
import org.uam.sistemahorarios.enums.EstadoVersion;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.DocenteRepository;

import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.uam.sistemahorarios.repository.MateriaRepository;
import org.uam.sistemahorarios.repository.UsuarioRepository;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.entity.Carrera;

@Service
@RequiredArgsConstructor
public class ClaseProgramadaService {
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final HorarioVersionRepository horarioVersionRepository;
    private final DocenteRepository docenteRepository;
    private final MateriaRepository materiaRepository;
    private final CarreraRepository carreraRepository;

    private final ReferenciaService referenciaService;
    private final ValidadorHorarioService validadorHorarioService;
    private final AccesoService accesoService;
    private final UsuarioRepository usuarioRepository;
    private final VersionesVigentes versionesVigentes;

    /** El horario de una versión: sus clases y, después, las compartidas que su carrera toma de otras. */
    public List<ClaseProgramada> listar(UUID horarioVersionId) {
        if (horarioVersionId == null) {
            throw new IllegalArgumentException("Indica la versión del horario.");
        }
        HorarioVersion version = referenciaService.obtener(
                horarioVersionRepository, horarioVersionId.toString(), "HorarioVersion");
        accesoService.exigirVer(version.getCarrera());
        return versionesVigentes.clasesQueVe(
                version.getPeriodoAcademico().getId(), version.getCarrera().getId(), version);
    }

    /** Obtiene una clase para mostrarla: solo si el usuario puede ver alguna de sus carreras. */
    public ClaseProgramada consultar(UUID id) {
        ClaseProgramada clase = obtener(id);
        accesoService.exigirVer(clase);
        return clase;
    }

    public ClaseProgramada obtener(UUID id) {
        return claseProgramadaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("ClaseProgramada no encontrada: " + id));
    }

    public ValidacionResultado validar(ClaseProgramadaRequest request, UUID claseExistenteId) {
        ClaseProgramada candidata = construir(request);
        Optional<ValidacionMensaje> bloqueo = claseExistenteId == null
                ? Optional.empty()
                : bloqueoDeVersion(obtener(claseExistenteId).getHorarioVersion());
        if (bloqueo.isEmpty()) {
            bloqueo = bloqueoDeVersion(candidata.getHorarioVersion());
        }
        if (bloqueo.isPresent()) {
            return new ValidacionResultado(false, List.of(bloqueo.get()));
        }
        return validadorHorarioService.validarAsignacion(candidata, claseExistenteId);
    }

    @Transactional
    public ClaseProgramada crear(ClaseProgramadaRequest request) {
        ClaseProgramada clase = construir(request);
        accesoService.exigirEditar(clase.getHorarioVersion().getCarrera());
        exigirCarreraDeSuVersion(clase);
        exigirEditable(clase.getHorarioVersion());
        ValidacionResultado resultado = validadorHorarioService.validarAsignacion(clase, null);
        if (!resultado.valido()) {
            throw new ReglaHorarioException(resultado.mensajes());
        }
        clase.setJustificacionBloqueo(justificacionVigente(clase));
        clase.setEstado(EstadoClase.REGISTRADO);
        Usuario autor = autor();
        clase.setCreadoPor(autor);
        clase.registrarEdicion(autor);
        return claseProgramadaRepository.save(clase);
    }

    @Transactional
    public ClaseProgramada actualizar(UUID id, ClaseProgramadaRequest request) {
        ClaseProgramada existente = obtener(id);
        accesoService.exigirEditar(existente);
        exigirEditable(existente.getHorarioVersion());
        if (Boolean.TRUE.equals(existente.getBloqueada()) && !Boolean.TRUE.equals(request.bloqueada())) {
            throw new IllegalArgumentException("No se puede desbloquear una clase bloqueada desde este endpoint.");
        }
        ClaseProgramada actualizada = construir(request);
        if (!actualizada.getHorarioVersion().getId().equals(existente.getHorarioVersion().getId())) {
            throw new IllegalArgumentException("Una clase no cambia de versión.");
        }
        actualizada.setId(existente.getId());
        exigirCarreraDeSuVersion(actualizada);
        ValidacionResultado resultado = validadorHorarioService.validarAsignacion(actualizada, id);
        if (!resultado.valido()) {
            throw new ReglaHorarioException(resultado.mensajes());
        }

        existente.setDocente(actualizada.getDocente());
        existente.setMateria(actualizada.getMateria());
        existente.setCarreras(actualizada.getCarreras());
        existente.setNumeroGrupo(actualizada.getNumeroGrupo());
        existente.setModalidadAsignada(actualizada.getModalidadAsignada());
        existente.setBloqueada(actualizada.getBloqueada());
        existente.setObservaciones(actualizada.getObservaciones());
        existente.setJustificacionBloqueo(justificacionVigente(actualizada));
        existente.reemplazarSesiones(actualizada.getSesiones());
        existente.registrarEdicion(autor());
        if (existente.getEstado() == EstadoClase.REGISTRADO || existente.getEstado() == EstadoClase.RECHAZADO) {
            existente.setEstado(EstadoClase.REGISTRADO);
        } else {
            existente.setEstado(EstadoClase.MODIFICADO);
        }
        return claseProgramadaRepository.save(existente);
    }

    public void eliminar(UUID id) {
        ClaseProgramada clase = obtener(id);
        accesoService.exigirEditar(clase);
        exigirEditable(clase.getHorarioVersion());
        if (Boolean.TRUE.equals(clase.getBloqueada())) {
            throw new IllegalArgumentException("No se puede eliminar una clase bloqueada.");
        }
        claseProgramadaRepository.delete(clase);
    }

    /** Las clases solo se crean, cambian o borran en una versión en borrador. */
    private static Optional<ValidacionMensaje> bloqueoDeVersion(HorarioVersion version) {
        if (version.isEditable()) {
            return Optional.empty();
        }
        // Una versión en revisión todavía se puede reabrir; las demás solo se corrigen con una nueva.
        String salida = version.getEstadosSiguientes().contains(EstadoVersion.BORRADOR)
                ? " Reábrela o crea una versión nueva para hacer cambios."
                : " Crea una versión nueva para hacer cambios.";
        return Optional.of(ValidacionMensaje.error("VERSION_NO_EDITABLE",
                "La versión " + version.getNumeroVersion() + " está " + version.getEstado().getFrase()
                        + " y sus clases ya no se cambian." + salida));
    }

    private static void exigirEditable(HorarioVersion version) {
        bloqueoDeVersion(version).ifPresent(mensaje -> {
            throw new ReglaHorarioException(List.of(mensaje));
        });
    }

    /** La justificación solo se guarda si alguna sesión todavía choca con un horario bloqueado. */
    private String justificacionVigente(ClaseProgramada clase) {
        return validadorHorarioService.bloqueoQueChoca(clase).isPresent() ? clase.getJustificacionBloqueo() : null;
    }

    /** El usuario de la sesión, o nulo sin sesión (seguridad apagada). */
    private Usuario autor() {
        return accesoService.usuario()
                .flatMap(usuario -> usuarioRepository.findById(usuario.getId()))
                .orElse(null);
    }

    /** La carrera de la versión es la dueña de la clase: tiene que estar entre las que la toman. */
    private static void exigirCarreraDeSuVersion(ClaseProgramada clase) {
        Carrera duena = clase.getHorarioVersion().getCarrera();
        if (clase.getCarreras().stream().noneMatch(carrera -> carrera.getId().equals(duena.getId()))) {
            throw new IllegalArgumentException(
                    "La clase debe incluir " + duena.descripcionCorta() + ", que es la carrera de su versión.");
        }
    }

    private ClaseProgramada construir(ClaseProgramadaRequest request) {
        HorarioVersion version = referenciaService.obtener(horarioVersionRepository, request.horarioVersionId(), "HorarioVersion");
        Docente docente = request.docenteId() != null && !request.docenteId().isBlank() 
            ? referenciaService.obtener(docenteRepository, request.docenteId(), "Docente") 
            : null;
        Materia materia = referenciaService.obtener(materiaRepository, request.materiaId(), "Materia");
        
        List<UUID> cIds = request.carreraIds().stream().map(UUID::fromString).collect(Collectors.toList());
        List<Carrera> listaCarreras = carreraRepository.findAllById(cIds);
        if (listaCarreras.isEmpty()) {
            throw new IllegalArgumentException("Debe seleccionar al menos una carrera válida.");
        }

        ClaseProgramada clase = new ClaseProgramada();
        clase.setHorarioVersion(version);
        clase.setDocente(docente);
        clase.setMateria(materia);
        clase.setCarreras(new HashSet<>(listaCarreras));
        clase.setNumeroGrupo(request.numeroGrupo());
        clase.setModalidadAsignada(request.modalidadAsignada());
        clase.setBloqueada(request.bloqueada() == null ? false : request.bloqueada());
        clase.setObservaciones(request.observaciones());
        clase.setJustificacionBloqueo(request.justificacionBloqueo() == null || request.justificacionBloqueo().isBlank()
                ? null
                : request.justificacionBloqueo().trim());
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
