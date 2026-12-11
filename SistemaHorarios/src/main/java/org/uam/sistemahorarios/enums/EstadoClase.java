package org.uam.sistemahorarios.enums;

public enum EstadoClase implements ConEtiqueta {
    REGISTRADO("Registrado"),
    ENVIADO("Enviado"),
    APROBADO("Aprobado"),
    MODIFICADO("Modificado"),
    RECHAZADO("Rechazado");

    private final String etiqueta;

    EstadoClase(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
