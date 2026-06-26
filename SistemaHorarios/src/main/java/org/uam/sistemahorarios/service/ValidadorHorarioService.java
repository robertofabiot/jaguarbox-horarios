package org.uam.sistemahorarios.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.BloqueoDocenteExterno;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.Modalidad;
import org.uam.sistemahorarios.enums.Turno;
import org.uam.sistemahorarios.repository.BloqueoDocenteExternoRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;

@Service
@RequiredArgsConstructor
public class ValidadorHorarioService {
    private static final LocalTime LIMITE_VIRTUALIDAD = LocalTime.of(17, 0);

    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final BloqueoDocenteExternoRepository bloqueoDocenteExternoRepository;

    public ValidacionResultado validarAsignacion(ClaseProgramada candidata, UUID claseExistenteId) {
        List<ValidacionMensaje> mensajes = new ArrayList<>();
        validarBloquesContinuos(candidata, mensajes);
        validarConflictoDocente(candidata, claseExistenteId, mensajes);
        validarConflictoGrupo(candidata, claseExistenteId, mensajes);
        validarVirtualidad(candidata, mensajes);
        validarTurnoPreferido(candidata, mensajes);
        validarCargaMateria(candidata, claseExistenteId, mensajes);
        boolean valido = mensajes.stream().noneMatch(m -> "ERROR".equals(m.severidad()));
        return new ValidacionResultado(valido, mensajes);
    }

    public void validarConflictoDocente(ClaseProgramada candidata, UUID claseExistenteId, List<ValidacionMensaje> mensajes) {
        List<ClaseProgramada> clases = claseProgramadaRepository.findByHorarioVersionIdAndDocenteId(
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
            boolean bloqueado = bloqueos.stream().anyMatch(bloqueo ->
                    bloqueo.getDiaSemana() == sesion.getDiaSemana()
                            && sesion.getHoraInicio().isBefore(bloqueo.getHoraFin())
                            && sesion.getHoraFin().isAfter(bloqueo.getHoraInicio()));
            if (bloqueado) {
                mensajes.add(ValidacionMensaje.error(
                        "BLOQUEO_DOCENTE_EXTERNO",
                        "El docente tiene un bloqueo externo en ese bloque horario."
                ));
                break;
            }
        }
    }

    public void validarConflictoGrupo(ClaseProgramada candidata, UUID claseExistenteId, List<ValidacionMensaje> mensajes) {
        List<ClaseProgramada> clases = claseProgramadaRepository.findByHorarioVersionIdAndGrupoId(
                candidata.getHorarioVersion().getId(),
                candidata.getGrupo().getId()
        );
        for (ClaseProgramada clase : clases) {
            if (clase.getId().equals(claseExistenteId)) {
                continue;
            }
            if (seSolapa(candidata, clase)) {
                mensajes.add(ValidacionMensaje.error(
                        "CONFLICTO_GRUPO",
                        "El grupo ya tiene otra clase en ese bloque horario."
                ));
                break;
            }
        }
    }

    public void validarVirtualidad(ClaseProgramada candidata, List<ValidacionMensaje> mensajes) {
        if (candidata.getModalidadAsignada() != Modalidad.VIRTUAL) {
            return;
        }
        boolean antesDeLasCinco = candidata.getSesiones().stream()
                .anyMatch(sesion -> sesion.getHoraInicio().isBefore(LIMITE_VIRTUALIDAD));
        if (antesDeLasCinco) {
            mensajes.add(ValidacionMensaje.error(
                    "VIRTUALIDAD",
                    "Las clases virtuales no pueden iniciar antes de las 5:00 p.m."
            ));
        }
    }

    public void validarTurnoPreferido(ClaseProgramada candidata, List<ValidacionMensaje> mensajes) {
        Turno turno = candidata.getGrupo().getTurnoPreferido();
        if (turno == null) {
            return;
        }
        boolean fueraTurno = candidata.getSesiones().stream().anyMatch(sesion -> switch (turno) {
            case MANANA -> sesion.getHoraInicio().isAfter(LocalTime.of(12, 0));
            case TARDE -> sesion.getHoraInicio().isBefore(LocalTime.of(12, 0)) || sesion.getHoraInicio().isAfter(LocalTime.of(17, 0));
            case NOCHE -> sesion.getHoraInicio().isBefore(LocalTime.of(17, 0));
        });
        if (fueraTurno) {
            mensajes.add(ValidacionMensaje.advertencia(
                    "TURNO_PREFERIDO",
                    "La asignacion queda fuera del turno preferido del grupo."
            ));
        }
    }

    public void validarCargaMateria(ClaseProgramada candidata, UUID claseExistenteId, List<ValidacionMensaje> mensajes) {
        List<ClaseProgramada> clases = claseProgramadaRepository.findByHorarioVersionId(candidata.getHorarioVersion().getId());
        int minutosAsignados = clases.stream()
                .filter(clase -> !clase.getId().equals(claseExistenteId))
                .filter(clase -> clase.getMateria().getId().equals(candidata.getMateria().getId()))
                .filter(clase -> clase.getGrupo().getId().equals(candidata.getGrupo().getId()))
                .flatMap(clase -> clase.getSesiones().stream())
                .mapToInt(SesionClase::calcularDuracionMinutos)
                .sum();
        minutosAsignados += candidata.getSesiones().stream().mapToInt(SesionClase::calcularDuracionMinutos).sum();
        int horas = minutosAsignados / 60;
        if (horas > candidata.getMateria().getHorasRequeridas()) {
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
