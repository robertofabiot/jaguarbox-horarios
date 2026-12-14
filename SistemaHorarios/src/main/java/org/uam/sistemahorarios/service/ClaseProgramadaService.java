package org.uam.sistemahorarios.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.ClaseProgramadaRequest;
import org.uam.sistemahorarios.dto.SalonAsignado;
import org.uam.sistemahorarios.dto.SesionClaseRequest;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Docente;

import org.uam.sistemahorarios.entity.Grupo;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.Salon;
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
    private final SalonService salonService;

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
        existente.getGrupo().setNumero(actualizada.getGrupo().getNumero());
        existente.getGrupo().setCantidadEstudiantes(actualizada.getGrupo().getCantidadEstudiantes());
        existente.setModalidadAsignada(actualizada.getModalidadAsignada());
        existente.setObservaciones(actualizada.getObservaciones());
        existente.setJustificacionBloqueo(justificacionVigente(actualizada));
        conservarSalones(existente, actualizada);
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
        claseProgramadaRepository.delete(clase);
    }

    /**
     * Asigna un salón a una sesión: lo puede hacer quien edita la clase, con la versión en borrador,
     * y solo si el salón no lo usa otra clase en esa franja. Si el grupo no cabe, lo asigna igual y
     * avisa.
     */
    @Transactional
    public SalonAsignado asignarSalon(UUID claseId, UUID sesionId, UUID salonId) {
        ClaseProgramada clase = obtener(claseId);
        SesionClase sesion = sesionDe(clase, sesionId);
        accesoService.exigirEditar(clase);
        exigirEditable(clase.getHorarioVersion());
        Salon salon = salonService.obtener(salonId);
        salonService.ocupante(salon, clase.getHorarioVersion().getPeriodoAcademico().getId(), sesion.getDiaSemana(),
                        sesion.getHoraInicio(), sesion.getHoraFin(), clase.getId())
                .ifPresent(ocupante -> {
                    throw new ReglaHorarioException(List.of(salonService.mensajeDeOcupado(salon, ocupante)));
                });
        sesion.setSalon(salon);
        claseProgramadaRepository.save(clase);

        List<ValidacionMensaje> advertencias = new ArrayList<>();
        Integer estudiantes = clase.getGrupo().getCantidadEstudiantes();
        if (estudiantes != null && salon.getCapacidad() < estudiantes) {
            advertencias.add(ValidacionMensaje.advertencia("SALON_PEQUENO", "El salón " + salon.getCodigo()
                    + " tiene capacidad para " + salon.getCapacidad() + " y el grupo tiene " + estudiantes
                    + " estudiantes."));
        }
        return new SalonAsignado(sesion.getId(), salon, advertencias);
    }

    @Transactional
    public void quitarSalon(UUID claseId, UUID sesionId) {
        ClaseProgramada clase = obtener(claseId);
        SesionClase sesion = sesionDe(clase, sesionId);
        accesoService.exigirEditar(clase);
        exigirEditable(clase.getHorarioVersion());
        sesion.setSalon(null);
        claseProgramadaRepository.save(clase);
    }

    private static SesionClase sesionDe(ClaseProgramada clase, UUID sesionId) {
        return clase.getSesiones().stream()
                .filter(sesion -> sesion.getId().equals(sesionId))
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión no encontrada: " + sesionId));
    }

    /**
     * Al cambiar las sesiones, las viejas y las nuevas se emparejan por posición (ordenadas por día
     * y hora de inicio). La nueva conserva el salón de la vieja si sigue libre en su nuevo horario;
     * si no, queda sin salón. Los salones de las sesiones que sobran se pierden.
     */
    private void conservarSalones(ClaseProgramada existente, ClaseProgramada actualizada) {
        Comparator<SesionClase> porHorario = Comparator.comparing(SesionClase::getDiaSemana)
                .thenComparing(SesionClase::getHoraInicio);
        List<SesionClase> viejas = existente.getSesiones().stream().sorted(porHorario).toList();
        List<SesionClase> nuevas = actualizada.getSesiones().stream().sorted(porHorario).toList();
        UUID periodoId = existente.getHorarioVersion().getPeriodoAcademico().getId();
        for (int i = 0; i < Math.min(viejas.size(), nuevas.size()); i++) {
            Salon salon = viejas.get(i).getSalon();
            SesionClase nueva = nuevas.get(i);
            if (salon != null && salonService.ocupante(salon, periodoId, nueva.getDiaSemana(), nueva.getHoraInicio(),
                    nueva.getHoraFin(), existente.getId()).isEmpty()) {
                nueva.setSalon(salon);
            }
        }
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
        clase.setGrupo(new Grupo(request.numeroGrupo(), request.cantidadEstudiantes()));
        clase.setModalidadAsignada(request.modalidadAsignada());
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
