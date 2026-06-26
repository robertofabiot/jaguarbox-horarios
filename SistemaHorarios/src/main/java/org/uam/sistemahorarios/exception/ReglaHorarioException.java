package org.uam.sistemahorarios.exception;

import java.util.List;
import org.uam.sistemahorarios.dto.ValidacionMensaje;

public class ReglaHorarioException extends RuntimeException {
    private final List<ValidacionMensaje> mensajes;

    public ReglaHorarioException(List<ValidacionMensaje> mensajes) {
        super("La asignacion no cumple las reglas del horario");
        this.mensajes = mensajes;
    }

    public List<ValidacionMensaje> getMensajes() {
        return mensajes;
    }
}
