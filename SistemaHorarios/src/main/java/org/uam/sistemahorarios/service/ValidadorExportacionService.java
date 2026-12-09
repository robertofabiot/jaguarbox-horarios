package org.uam.sistemahorarios.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Configuracion;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.entity.SesionClase;

/**
 * Revisa que el horario de una carrera esté completo antes de exportarlo a Sala Docente.
 */
@Service
public class ValidadorExportacionService {

    public ValidacionResultado validar(List<ClaseProgramada> clases, Configuracion configuracion) {
        List<ValidacionMensaje> mensajes = new ArrayList<>();
        validarConfiguracion(configuracion, mensajes);
        validarDocentes(clases, mensajes);
        validarHoras(clases, mensajes);
        boolean valido = mensajes.stream().noneMatch(m -> "ERROR".equals(m.severidad()));
        return new ValidacionResultado(valido, mensajes);
    }

    private void validarConfiguracion(Configuracion configuracion, List<ValidacionMensaje> mensajes) {
        if (configuracion == null
                || estaVacio(configuracion.getPeriodoAcademico())
                || estaVacio(configuracion.getFechaInicio())
                || estaVacio(configuracion.getFechaFin())) {
            mensajes.add(ValidacionMensaje.error(
                    "CONFIGURACION_INCOMPLETA",
                    "Faltan datos de exportación: completa el período académico y las fechas en Configuración."
            ));
        }
    }

    private void validarDocentes(List<ClaseProgramada> clases, List<ValidacionMensaje> mensajes) {
        for (ClaseProgramada clase : clases) {
            if (clase.getDocente() == null) {
                mensajes.add(ValidacionMensaje.error(
                        "SIN_DOCENTE",
                        clase.getMateria().getNombre() + ", grupo " + clase.getNumeroGrupo() + ": no tiene docente asignado."
                ));
            }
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

    private boolean estaVacio(String valor) {
        return valor == null || valor.isBlank();
    }
}
