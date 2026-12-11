package org.uam.sistemahorarios.enums;

public enum TipoSalon implements ConEtiqueta {
    AULA_NORMAL("Aula normal"),
    LABORATORIO("Laboratorio"),
    AUDITORIO("Auditorio"),
    VIRTUAL("Virtual");

    private final String etiqueta;

    TipoSalon(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
