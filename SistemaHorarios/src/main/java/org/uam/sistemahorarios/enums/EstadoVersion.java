package org.uam.sistemahorarios.enums;

import java.util.List;

/**
 * Estados de una versión del horario. Avanzan en orden: borrador, en revisión, exportada y, con la
 * respuesta de Sala Docente, aprobada o rechazada.
 *
 * <p>Solo el borrador se edita y se puede borrar. Una versión cerrada o enviada queda intacta:
 * para cambiarla se crea una versión nueva, que empieza en borrador.
 */
public enum EstadoVersion implements ConEtiqueta {
    BORRADOR("Borrador", "en borrador"),
    EN_REVISION("En revisión", "en revisión"),
    EXPORTADA("Exportada", "exportada"),
    APROBADA("Aprobada", "aprobada"),
    RECHAZADA("Rechazada", "rechazada");

    private final String etiqueta;
    private final String frase;

    EstadoVersion(String etiqueta, String frase) {
        this.etiqueta = etiqueta;
        this.frase = frase;
    }

    @Override
    public String getEtiqueta() {
        return etiqueta;
    }

    /** Para armar mensajes: "La versión 3 está {frase}". */
    public String getFrase() {
        return frase;
    }

    public boolean esEditable() {
        return this == BORRADOR;
    }

    /**
     * Estados a los que el coordinador puede pasar la versión. A {@link #EXPORTADA} no se pasa a
     * mano: se llega al descargar el Excel de una versión en revisión.
     */
    public List<EstadoVersion> siguientes() {
        return switch (this) {
            case BORRADOR -> List.of(EN_REVISION);
            case EN_REVISION -> List.of(BORRADOR);
            case EXPORTADA -> List.of(APROBADA, RECHAZADA);
            case APROBADA, RECHAZADA -> List.of();
        };
    }
}
