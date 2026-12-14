package org.uam.sistemahorarios.enums;

public enum EstadoExportacion implements ConEtiqueta {
    PENDIENTE("Pendiente"),
    GENERANDO("Generando"),
    GENERADA("Generada"),
    ERROR("Error");

    private final String etiqueta;

    EstadoExportacion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
