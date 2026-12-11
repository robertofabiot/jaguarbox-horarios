package org.uam.sistemahorarios.service;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.BloqueoDocenteExterno;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Docente;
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

    public ValidacionResultado validarAsignacion(ClaseProgramada candidata, UUID claseExistenteId) {
        List<ValidacionMensaje> mensajes = new ArrayList<>();
        validarBloquesContinuos(candidata, mensajes);
        validarConflictoDocente(candidata, claseExistenteId, mensajes);

        validarVirtualidad(candidata, mensajes);

        validarCargaMateria(candidata, claseExistenteId, mensajes);
        boolean valido = mensajes.stream().noneMatch(m -> "ERROR".equals(m.severidad()));
        return new ValidacionResultado(valido, mensajes);
    }

    public void validarConflictoDocente(ClaseProgramada candidata, UUID claseExistenteId, List<ValidacionMensaje> mensajes) {
        if (candidata.getDocente() == null) {
            return;
        }
        List<ClaseProgramada> clases = claseProgramadaRepository.findDistinctByHorarioVersionIdAndDocenteId(
                candidata.getHorarioVersion().getId(),
                candidata.getDocente().getId()
        );
        for (ClaseProgramada clase : clases) {
            if (clase.getId().equals(claseExistenteId)) {
                continue;
            }
            if (seSolapa(candidata, clase)) {
                mensajes.add(ValidacionMensaje.error(
                        "CONFLICTO_DOCENTE",
                        "El docente ya tiene una clase en ese bloque horario."
                ));
                break;
            }
        }

        List<BloqueoDocenteExterno> bloqueos = bloqueoDocenteExternoRepository.findByDocenteId(candidata.getDocente().getId());
        for (SesionClase sesion : candidata.getSesiones()) {
            BloqueoDocenteExterno choque = bloqueos.stream()
                    .filter(bloqueo -> bloqueo.getDiaSemana() == sesion.getDiaSemana()
                            && sesion.getHoraInicio().isBefore(bloqueo.getHoraFin())
                            && sesion.getHoraFin().isAfter(bloqueo.getHoraInicio()))
                    .findFirst()
                    .orElse(null);
            if (choque != null) {
                mensajes.add(ValidacionMensaje.error("BLOQUEO_DOCENTE_EXTERNO",
                        mensajeDeBloqueo(candidata.getDocente(), choque)));
                break;
            }
        }
    }

    /** Dice quién no está disponible, cuándo y, si se sabe, por qué: "Juan Pérez no está disponible el lunes de 08:00 a 10:00 (da clases en Ingeniería Industrial).". */
    private static String mensajeDeBloqueo(Docente docente, BloqueoDocenteExterno bloqueo) {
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
