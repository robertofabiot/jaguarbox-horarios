package org.uam.sistemahorarios.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.SesionClase;

/**
 * Revisa que el horario de una carrera esté completo antes de exportarlo a Sala Docente.
 */
@Service
@RequiredArgsConstructor
public class ValidadorExportacionService {

    private final ValidadorHorarioService validadorHorarioService;
    private final DocentesDelPeriodo docentesDelPeriodo;

    public ValidacionResultado validar(HorarioVersion version, List<ClaseProgramada> clases) {
        List<ValidacionMensaje> mensajes = new ArrayList<>();
        validarDocentes(version, clases, mensajes);
        validarBloqueos(clases, mensajes);
        validarHoras(clases, mensajes);
        boolean valido = mensajes.stream().noneMatch(m -> "ERROR".equals(m.severidad()));
        return new ValidacionResultado(valido, mensajes);
    }

    private void validarDocentes(HorarioVersion version, List<ClaseProgramada> clases, List<ValidacionMensaje> mensajes) {
        PeriodoAcademico periodo = version.getPeriodoAcademico();
        for (ClaseProgramada clase : clases) {
            if (clase.getDocente() == null) {
                mensajes.add(ValidacionMensaje.error(
                        "SIN_DOCENTE",
                        clase.getMateria().getNombre() + ", grupo " + clase.getNumeroGrupo() + ": no tiene docente asignado."
                ));
            } else if (!docentesDelPeriodo.disponible(clase.getDocente(), periodo)) {
                // Las clases se quedan como están, pero no se exportan hasta cambiar el docente.
                mensajes.add(ValidacionMensaje.error(
                        "DOCENTE_NO_DISPONIBLE",
                        clase.getMateria().getNombre() + ", grupo " + clase.getNumeroGrupo() + ": "
                                + clase.getDocente().getNombres() + " " + clase.getDocente().getApellidos()
                                + " no está disponible en " + periodo.getNombre() + "."
                ));
            }
        }
    }

    /**
     * Una clase en un horario que el docente tiene bloqueado se exporta solo con su justificación,
     * y la justificación queda a la vista como advertencia. Revisa de nuevo: el bloqueo pudo
     * agregarse después de armar la clase.
     */
    private void validarBloqueos(List<ClaseProgramada> clases, List<ValidacionMensaje> mensajes) {
        for (ClaseProgramada clase : clases) {
            validadorHorarioService.bloqueoQueChoca(clase).ifPresent(choque -> {
                String bloqueo = clase.getMateria().getNombre() + ", grupo " + clase.getNumeroGrupo() + ": "
                        + ValidadorHorarioService.mensajeDeBloqueo(clase.getDocente(), choque);
                String justificacion = clase.getJustificacionBloqueo();
                mensajes.add(justificacion == null || justificacion.isBlank()
                        ? ValidacionMensaje.error("BLOQUEO_DOCENTE_EXTERNO",
                                bloqueo + " Falta la justificación de la excepción.")
                        : ValidacionMensaje.advertencia("BLOQUEO_DOCENTE_EXTERNO",
                                bloqueo + " Justificación: " + justificacion));
            });
        }
    }

    private void validarHoras(List<ClaseProgramada> clases, List<ValidacionMensaje> mensajes) {
        Map<String, Integer> minutosPorGrupo = new LinkedHashMap<>();
        Map<String, ClaseProgramada> referenciaPorGrupo = new LinkedHashMap<>();
        for (ClaseProgramada clase : clases) {
            String clave = claveGrupo(clase.getMateria().getId(), clase.getNumeroGrupo());
            int minutos = clase.getSesiones().stream().mapToInt(SesionClase::calcularDuracionMinutos).sum();
            minutosPorGrupo.merge(clave, minutos, Integer::sum);
            referenciaPorGrupo.putIfAbsent(clave, clase);
        }

        minutosPorGrupo.forEach((clave, minutos) -> {
            ClaseProgramada clase = referenciaPorGrupo.get(clave);
            Materia materia = clase.getMateria();
            int minutosRequeridos = materia.getHorasSemanales() * 60;
            if (minutos < minutosRequeridos) {
                mensajes.add(ValidacionMensaje.error(
                        "HORAS_FALTANTES",
                        materia.getNombre() + ", grupo " + clase.getNumeroGrupo()
                                + ": faltan horas (requeridas: " + materia.getHorasSemanales()
                                + ", programadas: " + formatearHoras(minutos) + ")."
                ));
            }
        });
    }

    private String claveGrupo(UUID materiaId, Integer numeroGrupo) {
        return materiaId + "-" + numeroGrupo;
    }

    private String formatearHoras(int minutos) {
        if (minutos % 60 == 0) {
            return String.valueOf(minutos / 60);
        }
        return String.valueOf(minutos / 60.0);
    }
}
