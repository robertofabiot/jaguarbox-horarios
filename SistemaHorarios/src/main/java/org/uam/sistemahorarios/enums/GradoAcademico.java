package org.uam.sistemahorarios.enums;

public enum GradoAcademico implements ConEtiqueta {
    LICENCIATURA("Licenciatura"),
    INGENIERIA("Ingeniería"),
    MAESTRIA("Maestría"),
    DOCTORADO("Doctorado");

    private final String etiqueta;

    GradoAcademico(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }
}
