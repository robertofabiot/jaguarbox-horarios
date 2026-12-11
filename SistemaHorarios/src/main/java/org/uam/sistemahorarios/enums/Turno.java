package org.uam.sistemahorarios.enums;

public enum Turno implements ConEtiqueta {
    MANANA("Mañana"),
    TARDE("Tarde"),
    NOCHE("Noche");

    private final String etiqueta;

    Turno(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
