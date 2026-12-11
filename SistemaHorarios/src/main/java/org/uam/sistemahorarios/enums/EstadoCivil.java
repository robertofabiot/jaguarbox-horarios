package org.uam.sistemahorarios.enums;

public enum EstadoCivil implements ConEtiqueta {
    SOLTERO("Soltero(a)"),
    CASADO("Casado(a)"),
    DIVORCIADO("Divorciado(a)"),
    VIUDO("Viudo(a)");

    private final String etiqueta;

    EstadoCivil(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
