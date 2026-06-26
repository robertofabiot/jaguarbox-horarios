package org.uam.sistemahorarios.dto;

public record ValidacionMensaje(
        String codigo,
        String severidad,
        String mensaje
) {
    public static ValidacionMensaje error(String codigo, String mensaje) {
        return new ValidacionMensaje(codigo, "ERROR", mensaje);
    }

    public static ValidacionMensaje advertencia(String codigo, String mensaje) {
        return new ValidacionMensaje(codigo, "ADVERTENCIA", mensaje);
    }
}
