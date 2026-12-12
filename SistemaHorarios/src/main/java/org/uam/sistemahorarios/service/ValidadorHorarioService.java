package org.uam.sistemahorarios.service;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.BloqueoDocenteExterno;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.Modalidad;

import org.uam.sistemahorarios.repository.BloqueoDocenteExternoRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;

@Service
@RequiredArgsConstructor
public class ValidadorHorarioService {
    private static final LocalTime LIMITE_VIRTUALIDAD = LocalTime.of(17, 0);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final BloqueoDocenteExternoRepository bloqueoDocenteExternoRepository;
    private final VersionesVigentes versionesVigentes;
    private final DocentesDelPeriodo docentesDelPeriodo;

    public ValidacionResultado validarAsignacion(ClaseProgramada candidata, UUID claseExistenteId) {
        List<ValidacionMensaje> mensajes = new ArrayList<>();
        validarBloquesContinuos(candidata, mensajes);
        validarSesionesPropias(candidata, mensajes);
        validarMateriaYGrupo(candidata, claseExistenteId, mensajes);
        validarDocenteDisponible(candidata, mensajes);
        validarConflictoDocente(candidata, claseExistenteId, mensajes);

        validarVirtualidad(candidata, mensajes);

        validarCargaMateria(candidata, claseExistenteId, mensajes);
        boolean valido = mensajes.stream().noneMatch(m -> "ERROR".equals(m.severidad()));
        return new ValidacionResultado(valido, mensajes);
    }

    /** Una clase no puede tener a un docente que no está en la lista del período de su versión. */
    private void validarDocenteDisponible(ClaseProgramada candidata, List<ValidacionMensaje> mensajes) {
        Docente docente = candidata.getDocente();
        if (docente == null) {
            return;
        }
        PeriodoAcademico periodo = candidata.getHorarioVersion().getPeriodoAcademico();
        if (!docentesDelPeriodo.disponible(docente, periodo)) {
            mensajes.add(ValidacionMensaje.error("DOCENTE_NO_DISPONIBLE",
                    docente.getNombres() + " " + docente.getApellidos() + " no está disponible en "
                            + periodo.getNombre() + ". Elige otro docente o agrégalo al semestre con "
                            + "«Añadir profesor» y su correo."));
        }
    }

    public void validarConflictoDocente(ClaseProgramada candidata, UUID claseExistenteId, List<ValidacionMensaje> mensajes) {
        if (candidata.getDocente() == null) {
            return;
        }
        // Las de su misma versión y las de la versión vigente de cada otra carrera del período.
        HorarioVersion version = candidata.getHorarioVersion();
        List<ClaseProgramada> clases = new ArrayList<>(claseProgramadaRepository.findDistinctByHorarioVersionIdAndDocenteId(
                version.getId(),
                candidata.getDocente().getId()
        ));
        clases.addAll(versionesVigentes.clasesVigentesDeOtrasCarreras(
                version.getPeriodoAcademico().getId(),
                version.getCarrera().getId(),
                candidata.getDocente().getId()
        ));
        for (ClaseProgramada clase : clases) {
            if (clase.getId().equals(claseExistenteId)) {
                continue;
            }
            if (seSolapa(candidata, clase)) {
                mensajes.add(ValidacionMensaje.error(
                        "CONFLICTO_DOCENTE",
                        "El docente ya tiene clase en ese horario: " + clase.getMateria().getNombre()
                                + " grupo " + clase.getNumeroGrupo() + " de "
                                + clase.getHorarioVersion().getCarrera().descripcionCorta() + "."
                ));
                break;
            }
        }

        validarBloqueoExterno(candidata, mensajes);
    }

    /**
     * Un horario que el docente tiene bloqueado admite una excepción: el docente puede aceptar dar
     * clase ahí. Sin justificación es un error; con ella, una advertencia que queda a la vista.
     */
    private void validarBloqueoExterno(ClaseProgramada candidata, List<ValidacionMensaje> mensajes) {
        bloqueoQueChoca(candidata).ifPresent(choque -> {
            String bloqueo = mensajeDeBloqueo(candidata.getDocente(), choque);
            String justificacion = candidata.getJustificacionBloqueo();
            mensajes.add(justificacion == null
                    ? ValidacionMensaje.error("BLOQUEO_DOCENTE_EXTERNO", bloqueo
                            + " Si el docente aceptó dar clase en ese horario, escribe la justificación de la excepción.")
                    : ValidacionMensaje.advertencia("BLOQUEO_DOCENTE_EXTERNO", bloqueo
                            + " Excepción justificada: " + justificacion));
        });
    }

    /** El primer horario bloqueado del docente con el que choca alguna sesión de la clase. */
    public Optional<BloqueoDocenteExterno> bloqueoQueChoca(ClaseProgramada clase) {
        if (clase.getDocente() == null) {
            return Optional.empty();
        }
        List<BloqueoDocenteExterno> bloqueos = bloqueoDocenteExternoRepository.findByDocenteId(clase.getDocente().getId());
        return clase.getSesiones().stream()
                .flatMap(sesion -> bloqueos.stream()
                        .filter(bloqueo -> bloqueo.getDiaSemana() == sesion.getDiaSemana()
                                && sesion.getHoraInicio().isBefore(bloqueo.getHoraFin())
                                && sesion.getHoraFin().isAfter(bloqueo.getHoraInicio())))
                .findFirst();
    }

    /** Dice quién no está disponible, cuándo y, si se sabe, por qué: "Juan Pérez no está disponible el lunes de 08:00 a 10:00 (da clases en Ingeniería Industrial).". */
    public static String mensajeDeBloqueo(Docente docente, BloqueoDocenteExterno bloqueo) {
        String nombre = docente.getNombres() + " " + docente.getApellidos();
        String dia = bloqueo.getDiaSemana().getEtiqueta().toLowerCase();
        String origen = bloqueo.getCarreraOrigen() == null || bloqueo.getCarreraOrigen().isBlank()
                ? ""
                : " (da clases en " + bloqueo.getCarreraOrigen() + ")";
        return nombre + " no está disponible el " + dia + " de " + bloqueo.getHoraInicio().format(HORA)
                + " a " + bloqueo.getHoraFin().format(HORA) + origen + ".";
    }



    public void validarVirtualidad(ClaseProgramada candidata, List<ValidacionMensaje> mensajes) {
        if (candidata.getModalidadAsignada() != Modalidad.VIRTUAL) {
            return;
        }
        boolean antesDeLasCinco = candidata.getSesiones().stream()
                .anyMatch(sesion -> sesion.getHoraInicio().isBefore(LIMITE_VIRTUALIDAD));
        if (antesDeLasCinco) {
            mensajes.add(ValidacionMensaje.advertencia(
                    "VIRTUALIDAD",
                    "Las clases virtuales no pueden iniciar antes de las 5:00 p.m."
            ));
        }
    }



    /** Un grupo no puede estar en dos sesiones de la misma clase a la vez. */
    public void validarSesionesPropias(ClaseProgramada candidata, List<ValidacionMensaje> mensajes) {
        List<SesionClase> sesiones = new ArrayList<>(candidata.getSesiones());
        for (int i = 0; i < sesiones.size(); i++) {
            for (int j = i + 1; j < sesiones.size(); j++) {
                SesionClase una = sesiones.get(i);
                SesionClase otra = sesiones.get(j);
                if (una.seSolapaCon(otra)) {
                    mensajes.add(ValidacionMensaje.error("SESIONES_SE_CRUZAN",
                            "Las sesiones de la clase se cruzan entre sí: " + una.getDiaSemana().getEtiqueta().toLowerCase()
                                    + " de " + una.getHoraInicio().format(HORA) + " a " + una.getHoraFin().format(HORA)
                                    + " y de " + otra.getHoraInicio().format(HORA) + " a " + otra.getHoraFin().format(HORA)
                                    + "."));
                    return;
                }
            }
        }
    }

    /** En lo que ve cada carrera de la clase, una materia y un número de grupo son una sola clase. */
    public void validarMateriaYGrupo(ClaseProgramada candidata, UUID claseExistenteId, List<ValidacionMensaje> mensajes) {
        HorarioVersion version = candidata.getHorarioVersion();
        UUID duena = version.getCarrera().getId();
        for (Carrera carrera : candidata.getCarreras()) {
            boolean repetida = versionesVigentes
                    .clasesQueVe(version.getPeriodoAcademico().getId(), carrera.getId(),
                            carrera.getId().equals(duena) ? version : null)
                    .stream()
                    // Las otras carreras ven la versión vigente de la dueña. Si se edita una versión
                    // anterior, esas son copias de las mismas clases y no cuentan como duplicado.
                    .filter(clase -> clase.getHorarioVersion().getId().equals(version.getId())
                            || !clase.getHorarioVersion().getCarrera().getId().equals(duena))
                    .anyMatch(clase -> !clase.getId().equals(claseExistenteId)
                            && clase.getMateria().getId().equals(candidata.getMateria().getId())
                            && clase.getNumeroGrupo().equals(candidata.getNumeroGrupo()));
            if (repetida) {
                mensajes.add(ValidacionMensaje.error("MATERIA_GRUPO_DUPLICADO",
                        "Ya existe " + candidata.getMateria().getNombre() + " grupo " + candidata.getNumeroGrupo()
                                + " en el horario de " + carrera.descripcionCorta()
                                + ". Agrega las sesiones a esa clase en lugar de crear otra."));
                return;
            }
        }
    }

    public void validarCargaMateria(ClaseProgramada candidata, UUID claseExistenteId, List<ValidacionMensaje> mensajes) {
        List<ClaseProgramada> clases = claseProgramadaRepository.findDistinctByHorarioVersionId(candidata.getHorarioVersion().getId());
        int minutosAsignados = clases.stream()
                .filter(clase -> !clase.getId().equals(claseExistenteId))
                .filter(clase -> clase.getMateria().getId().equals(candidata.getMateria().getId()))
                .filter(clase -> clase.getNumeroGrupo().equals(candidata.getNumeroGrupo()))
                .flatMap(clase -> clase.getSesiones().stream())
                .mapToInt(SesionClase::calcularDuracionMinutos)
                .sum();
        minutosAsignados += candidata.getSesiones().stream().mapToInt(SesionClase::calcularDuracionMinutos).sum();
        int horas = minutosAsignados / 60;
        if (horas > candidata.getMateria().getHorasSemanales()) {
            mensajes.add(ValidacionMensaje.error(
                    "CARGA_MATERIA",
                    "La materia supera las horas requeridas para este grupo."
            ));
        }
    }

    public void validarBloquesContinuos(ClaseProgramada candidata, List<ValidacionMensaje> mensajes) {
        for (SesionClase sesion : candidata.getSesiones()) {
            if (sesion.getHoraInicio() == null || sesion.getHoraFin() == null || !sesion.getHoraInicio().isBefore(sesion.getHoraFin())) {
                mensajes.add(ValidacionMensaje.error("BLOQUE_INVALIDO", "Cada sesion debe iniciar antes de finalizar."));
                return;
            }
            int minutos = sesion.calcularDuracionMinutos();
            if (minutos <= 0 || minutos % 30 != 0) {
                mensajes.add(ValidacionMensaje.error("BLOQUE_NO_CONTINUO", "Las sesiones deben usar bloques continuos de 30 minutos."));
                return;
            }
        }
    }

    private boolean seSolapa(ClaseProgramada candidata, ClaseProgramada existente) {
        return candidata.getSesiones().stream()
                .anyMatch(sesionCandidata -> existente.getSesiones().stream()
                        .anyMatch(sesionCandidata::seSolapaCon));
    }
}
