package org.uam.sistemahorarios.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.metadata.ConstraintDescriptor;
import java.util.Locale;
import java.util.Map;

/**
 * Convierte una validación fallida en un aviso en español para quien usa la app: "Falta el nombre.",
 * "El código admite hasta 20 caracteres.". Si la validación trae su propio mensaje, se usa ese.
 */
final class MensajesDeValidacion {

    /** Cómo se nombra cada campo en un aviso, con su artículo. */
    private static final Map<String, String> CAMPOS = Map.ofEntries(
            Map.entry("anio", "el año"),
            Map.entry("apellidos", "los apellidos"),
            Map.entry("cantidadEstudiantes", "la cantidad de estudiantes"),
            Map.entry("capacidad", "la capacidad"),
            Map.entry("carrera", "la carrera"),
            Map.entry("carreraId", "la carrera"),
            Map.entry("carreraIds", "las carreras"),
            Map.entry("carreraOrigen", "la carrera de origen"),
            Map.entry("cedula", "la cédula"),
            Map.entry("claseProgramada", "la clase"),
            Map.entry("codigo", "el código"),
            Map.entry("codigoCarrera", "la carrera"),
            Map.entry("color", "el color"),
            Map.entry("correo", "el correo"),
            Map.entry("correoInstitucional", "el correo institucional"),
            Map.entry("descripcion", "la descripción"),
            Map.entry("dia", "el día"),
            Map.entry("diaSemana", "el día"),
            Map.entry("diasAlertaEnviado", "los días de aviso"),
            Map.entry("disponible", "la disponibilidad"),
            Map.entry("docente", "el docente"),
            Map.entry("docenteId", "el docente"),
            Map.entry("domicilio", "el domicilio"),
            Map.entry("edificio", "el edificio"),
            Map.entry("estado", "el estado"),
            Map.entry("estadoCivil", "el estado civil"),
            Map.entry("expDocente", "la experiencia docente"),
            Map.entry("expLaboral", "la experiencia laboral"),
            Map.entry("facultad", "la facultad"),
            Map.entry("fechaFin", "la fecha de fin"),
            Map.entry("fechaInicio", "la fecha de inicio"),
            Map.entry("grupo", "el grupo"),
            Map.entry("grupos", "los grupos"),
            Map.entry("horaFin", "la hora de fin"),
            Map.entry("horaInicio", "la hora de inicio"),
            Map.entry("horarioVersion", "la versión del horario"),
            Map.entry("horarioVersionId", "la versión del horario"),
            Map.entry("horasSemanales", "las horas semanales"),
            Map.entry("horasTotales", "las horas totales"),
            Map.entry("id", "el identificador"),
            Map.entry("justificacionBloqueo", "la justificación"),
            Map.entry("materia", "la materia"),
            Map.entry("materiaId", "la materia"),
            Map.entry("modalidadAsignada", "la modalidad"),
            Map.entry("modalidadTentativa", "la modalidad"),
            Map.entry("nivelAcademico", "el nivel académico"),
            Map.entry("nombre", "el nombre"),
            Map.entry("nombreArchivo", "el nombre del archivo"),
            Map.entry("nombreCompleto", "el nombre completo"),
            Map.entry("nombres", "los nombres"),
            Map.entry("numero", "el número"),
            Map.entry("numeroGrupo", "el número de grupo"),
            Map.entry("numeroVersion", "el número de versión"),
            Map.entry("observacion", "la observación"),
            Map.entry("observaciones", "las observaciones"),
            Map.entry("password", "la contraseña"),
            Map.entry("passwordHash", "la contraseña"),
            Map.entry("periodoAcademico", "el período académico"),
            Map.entry("periodoAcademicoId", "el período académico"),
            Map.entry("periodoId", "el período académico"),
            Map.entry("rol", "el rol"),
            Map.entry("rutaArchivo", "la ruta del archivo"),
            Map.entry("salonId", "el salón"),
            Map.entry("semestre", "el semestre"),
            Map.entry("sesiones", "las sesiones"),
            Map.entry("sexo", "el sexo"),
            Map.entry("telefono", "el teléfono"),
            Map.entry("tipo", "el tipo"),
            Map.entry("ultimoGradoAcad", "el último grado académico"),
            Map.entry("usuario", "el usuario"));

    private MensajesDeValidacion() {
    }

    /**
     * El aviso de una validación fallida.
     *
     * @param campo la ruta del campo, como "nombre" o "sesiones[0].horaInicio"
     */
    static String de(String campo, ConstraintViolation<?> violacion) {
        if (violacion == null) {
            return "Revisa " + nombreDe(campo) + ".";
        }
        // Un mensaje escrito en la anotación ya está en español; los de la librería vienen como {clave}.
        if (!violacion.getMessageTemplate().startsWith("{")) {
            return violacion.getMessage();
        }
        ConstraintDescriptor<?> regla = violacion.getConstraintDescriptor();
        String nombre = nombreDe(campo);
        boolean plural = nombre.startsWith("los ") || nombre.startsWith("las ");
        String debe = plural ? "deben" : "debe";
        Map<String, Object> atributos = regla.getAttributes();
        return switch (regla.getAnnotation().annotationType().getSimpleName()) {
            case "NotNull", "NotBlank", "NotEmpty" -> (plural ? "Faltan " : "Falta ") + nombre + ".";
            case "Size" -> {
                int min = (Integer) atributos.get("min");
                int max = (Integer) atributos.get("max");
                yield min > 0
                        ? mayuscula(nombre) + " " + debe + " tener entre " + min + " y " + max + " caracteres."
                        : mayuscula(nombre) + (plural ? " admiten" : " admite") + " hasta " + max + " caracteres.";
            }
            case "Min" -> mayuscula(nombre) + " " + debe + " ser " + atributos.get("value") + " o más.";
            case "Max" -> mayuscula(nombre) + " " + debe + " ser " + atributos.get("value") + " o menos.";
            case "Email" -> mayuscula(nombre) + " no es un correo válido.";
            default -> mayuscula(nombre) + (plural ? " no son válidos." : " no es válido.");
        };
    }

    /** "sesiones[0].horaInicio" → "la hora de inicio"; un campo sin nombre conocido sale tal cual. */
    static String nombreDe(String campo) {
        String ultimo = campo.substring(campo.lastIndexOf('.') + 1).replaceAll("\\[.*]", "");
        return CAMPOS.getOrDefault(ultimo, "el campo " + ultimo);
    }

    /** "el día" → "del día"; "la hora" → "de la hora". */
    static String conDe(String nombre) {
        return nombre.startsWith("el ") ? "del " + nombre.substring(3) : "de " + nombre;
    }

    private static String mayuscula(String texto) {
        return texto.substring(0, 1).toUpperCase(Locale.ROOT) + texto.substring(1);
    }
}
