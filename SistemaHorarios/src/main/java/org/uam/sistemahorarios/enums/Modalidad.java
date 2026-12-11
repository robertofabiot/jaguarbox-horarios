package org.uam.sistemahorarios.enums;

public enum Modalidad implements ConEtiqueta {
    PRESENCIAL("Presencial"),
    VIRTUAL("Virtual"),
    HIBRIDA("Híbrida");

    private final String etiqueta;

    Modalidad(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
