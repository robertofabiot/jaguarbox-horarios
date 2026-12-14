package org.uam.sistemahorarios.enums;

public enum Rol implements ConEtiqueta {
    COORDINADOR("Coordinador"),
    DECANO("Decano"),
    ADMINISTRADOR("Administrador");

    private final String etiqueta;

    Rol(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
