package org.uam.sistemahorarios.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.HorarioVersionRequest;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.enums.EstadoVersion;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.ExportacionRepository;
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
    private final CarreraRepository carreraRepository;
    private final ExportacionRepository exportacionRepository;
    private final ReferenciaService referenciaService;
    private final UsuarioActualService usuarioActualService;
    private final AccesoService accesoService;

    /** Las versiones de las carreras que el usuario puede ver, filtradas por período y carrera-semestre. */
    public List<HorarioVersion> listar(UUID periodoId, UUID carreraId) {
        if (carreraId != null) {
            accesoService.exigirVer(carrera(carreraId.toString()));
        }
        List<HorarioVersion> versiones;
        if (periodoId != null) {
            versiones = horarioVersionRepository.findByPeriodoAcademicoIdOrderByNumeroVersionDesc(periodoId);
        } else if (carreraId != null) {
            versiones = horarioVersionRepository.findByCarreraId(carreraId);
        } else {
            versiones = horarioVersionRepository.findAll();
        }
        return versiones.stream()
                .filter(version -> carreraId == null || version.getCarrera().getId().equals(carreraId))
                .filter(version -> accesoService.puedeVer(version.getCarrera()))
                .toList();
    }

    public HorarioVersion obtener(UUID id) {
        return horarioVersionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("HorarioVersion no encontrada: " + id));
    }

    /** Una versión nueva empieza siempre en borrador. */
    @Transactional
    public HorarioVersion crear(HorarioVersionRequest request) {
        if (request.carreraId() == null || request.carreraId().isBlank()) {
            throw new IllegalArgumentException("Indica la carrera-semestre de la versión.");
        }
        Carrera carrera = carrera(request.carreraId());
        accesoService.exigirEditar(carrera);
        if (request.estado() != null && request.estado() != EstadoVersion.BORRADOR) {
            throw regla("TRANSICION_INVALIDA", "Una versión nueva empieza en borrador.");
        }
        HorarioVersion version = new HorarioVersion();
        Usuario creador = actor(request.usuarioId())
                .orElseThrow(() -> new IllegalArgumentException("Indica usuarioId o inicia sesión para crear una versión."));
        version.setUsuario(creador);
        version.setModificadoPor(creador);
        version.setPeriodoAcademico(periodo(request.periodoAcademicoId()));
        version.setCarrera(carrera);
        version.setNumeroVersion(request.numeroVersion() != null
                ? request.numeroVersion()
                : horarioVersionRepository.obtenerUltimoNumeroVersion(
                        version.getPeriodoAcademico().getId(), carrera.getId()) + 1);
        version.setEstado(EstadoVersion.BORRADOR);
        version.setObservaciones(request.observaciones());
        return horarioVersionRepository.save(version);
    }

    /**
     * Cambia las observaciones y, si el estado es otro, lo avanza con las mismas reglas que
     * {@link #cambiarEstado}. El período, la carrera y el número de una versión no cambian.
     */
    @Transactional
    public HorarioVersion actualizar(UUID id, HorarioVersionRequest request) {
        HorarioVersion version = obtener(id);
        accesoService.exigirEditar(version.getCarrera());
        if (request.carreraId() != null && !request.carreraId().isBlank()
                && !referenciaService.uuid(request.carreraId()).equals(version.getCarrera().getId())) {
            throw new IllegalArgumentException("Una versión no cambia de carrera.");
        }
        if (!periodo(request.periodoAcademicoId()).getId().equals(version.getPeriodoAcademico().getId())) {
            throw new IllegalArgumentException("Una versión no cambia de período.");
        }
        if (request.numeroVersion() != null && !request.numeroVersion().equals(version.getNumeroVersion())) {
            throw new IllegalArgumentException("Una versión no cambia de número.");
        }
        if (request.estado() != null && request.estado() != version.getEstado()) {
            avanzar(version, request.estado());
        }
        version.setObservaciones(request.observaciones());
        actor(request.usuarioId()).ifPresent(version::setModificadoPor);
        return horarioVersionRepository.save(version);
    }

    /** Pasa la versión a otro estado si el orden lo permite (ver {@link EstadoVersion#siguientes()}). */
    @Transactional
    public HorarioVersion cambiarEstado(UUID id, EstadoVersion destino) {
        HorarioVersion version = obtener(id);
        accesoService.exigirEditar(version.getCarrera());
        if (destino == version.getEstado()) {
            return version;
        }
        avanzar(version, destino);
        actor(null).ifPresent(version::setModificadoPor);
        return horarioVersionRepository.save(version);
    }

    /** Cerrar es pasar el borrador a revisión: deja de poder editarse hasta que se reabra. */
    @Transactional
    public HorarioVersion cerrar(UUID id) {
        return cambiarEstado(id, EstadoVersion.EN_REVISION);
    }

    /**
     * Al descargar el Excel de una versión en revisión, la versión queda exportada. Se llama
     * dentro de la transacción de la exportación.
     */
    public void marcarExportada(HorarioVersion version) {
        if (version.getEstado() != EstadoVersion.EN_REVISION) {
            return;
        }
        version.setEstado(EstadoVersion.EXPORTADA);
        actor(null).ifPresent(version::setModificadoPor);
        horarioVersionRepository.save(version);
    }

    @Transactional
    public HorarioVersion duplicar(UUID id, String observaciones) {
        HorarioVersion origen = obtener(id);
        accesoService.exigirEditar(origen.getCarrera());
        int ultima = horarioVersionRepository.obtenerUltimoNumeroVersion(
                origen.getPeriodoAcademico().getId(), origen.getCarrera().getId());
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

    /**
     * Borra un borrador junto con sus clases y sesiones. Las demás versiones quedan como historial.
     * Tampoco se borra la única versión de la carrera-semestre en el período, ni una que tenga clases
     * que el usuario no puede editar, como las compartidas que creó otro coordinador.
     */
    @Transactional
    public void eliminar(UUID id) {
        HorarioVersion version = obtener(id);
        accesoService.exigirEditar(version.getCarrera());
        String laVersion = "La versión " + version.getNumeroVersion();
        if (version.getEstado() != EstadoVersion.BORRADOR) {
            throw regla("VERSION_NO_BORRABLE", laVersion + " está " + version.getEstado().getFrase()
                    + ". Solo se borran las versiones en borrador.");
        }
        if (horarioVersionRepository.countByPeriodoAcademicoIdAndCarreraId(
                version.getPeriodoAcademico().getId(), version.getCarrera().getId()) <= 1) {
            throw regla("UNICA_VERSION", laVersion + " es la única de " + version.getCarrera().descripcionCorta()
                    + " en " + version.getPeriodoAcademico().getNombre() + " y no se puede borrar.");
        }
        if (exportacionRepository.existsByHorarioVersionId(id)) {
            throw regla("VERSION_CON_EXPORTACIONES", laVersion + " ya tiene exportaciones registradas y no se puede borrar.");
        }
        List<ClaseProgramada> clases = claseProgramadaRepository.findDistinctByHorarioVersionId(id);
        long ajenas = clases.stream().filter(clase -> !accesoService.puedeEditar(clase)).count();
        if (ajenas > 0) {
            throw regla("VERSION_CON_CLASES_AJENAS", laVersion + " tiene " + (ajenas == 1
                    ? "1 clase que no puedes editar"
                    : ajenas + " clases que no puedes editar")
                    + ", de otras carreras. Solo la puede borrar quien pueda editar todas sus clases.");
        }
        claseProgramadaRepository.deleteAll(clases);
        horarioVersionRepository.delete(version);
    }

    /**
     * Crea la versión 1 en borrador de una carrera-semestre en un período, si todavía no tiene
     * ninguna. No revisa permisos: la crea el sistema al nacer el período o la carrera.
     */
    @Transactional
    public void crearVersionInicial(PeriodoAcademico periodo, Carrera carrera, Usuario creador) {
        if (horarioVersionRepository.countByPeriodoAcademicoIdAndCarreraId(periodo.getId(), carrera.getId()) > 0) {
            return;
        }
        HorarioVersion version = new HorarioVersion();
        version.setUsuario(creador);
        version.setModificadoPor(creador);
        version.setPeriodoAcademico(periodo);
        version.setCarrera(carrera);
        version.setNumeroVersion(1);
        version.setEstado(EstadoVersion.BORRADOR);
        version.setObservaciones("Versión inicial");
        horarioVersionRepository.save(version);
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

    private Carrera carrera(String carreraId) {
        return referenciaService.obtener(carreraRepository, carreraId, "Carrera");
    }

    private PeriodoAcademico periodo(String periodoAcademicoId) {
        return referenciaService.obtener(periodoAcademicoRepository, periodoAcademicoId, "PeriodoAcademico");
    }

    private static void avanzar(HorarioVersion version, EstadoVersion destino) {
        if (!version.getEstado().siguientes().contains(destino)) {
            throw regla("TRANSICION_INVALIDA", explicarTransicion(version, destino));
        }
        version.setEstado(destino);
    }

    private static String explicarTransicion(HorarioVersion version, EstadoVersion destino) {
        String esta = "La versión " + version.getNumeroVersion() + " está " + version.getEstado().getFrase();
        return switch (version.getEstado()) {
            case BORRADOR -> esta + ": primero hay que cerrarla (pasarla a En revisión).";
            case EN_REVISION -> destino == EstadoVersion.EXPORTADA
                    ? esta + ": pasa a Exportada al descargar su Excel."
                    : esta + ": solo se puede reabrir o exportar.";
            case EXPORTADA -> esta + ": solo se puede marcar como Aprobada o Rechazada.";
            case APROBADA, RECHAZADA -> esta + " y ya no cambia de estado. Para corregirla, crea una versión nueva.";
        };
    }

    private static ReglaHorarioException regla(String codigo, String mensaje) {
        return new ReglaHorarioException(List.of(ValidacionMensaje.error(codigo, mensaje)));
    }
}
