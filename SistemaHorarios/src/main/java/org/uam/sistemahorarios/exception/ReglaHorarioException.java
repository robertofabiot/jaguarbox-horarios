package org.uam.sistemahorarios.exception;

import java.util.List;
import org.uam.sistemahorarios.dto.ValidacionMensaje;

public class ReglaHorarioException extends RuntimeException {
    private final List<ValidacionMensaje> mensajes;

    public ReglaHorarioException(List<ValidacionMensaje> mensajes) {
        super("La asignacion no cumple las reglas del horario");
        this.mensajes = mensajes;
    }

    /**
     * Para borrar algo que todavía usan clases activas. Las materias, docentes y carreras se
     * borran de forma lógica: si se dejara, esas clases apuntarían a algo que ya no se puede cargar.
     */
    public static ReglaHorarioException enUso(String codigo, String que, long clases) {
        return new ReglaHorarioException(List.of(ValidacionMensaje.error(codigo,
                que + " tiene " + (clases == 1
                        ? "1 clase programada. Bórrala o cámbiala primero."
                        : clases + " clases programadas. Bórralas o cámbialas primero."))));
    }

    public List<ValidacionMensaje> getMensajes() {
        return mensajes;
    }
}
