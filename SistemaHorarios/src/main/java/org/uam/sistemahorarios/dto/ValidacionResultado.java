package org.uam.sistemahorarios.dto;

import java.util.List;

public record ValidacionResultado(
        boolean valido,
        List<ValidacionMensaje> mensajes
) {
}
