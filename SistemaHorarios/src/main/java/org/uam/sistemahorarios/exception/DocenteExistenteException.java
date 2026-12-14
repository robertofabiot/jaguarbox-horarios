package org.uam.sistemahorarios.exception;

import java.util.UUID;

/** Se intentó crear un docente con el correo de uno que ya existe. Lleva su id para poder agregarlo al semestre. */
public class DocenteExistenteException extends RuntimeException {
    private final UUID docenteId;
    private final boolean disponible;

    public DocenteExistenteException(UUID docenteId, boolean disponible, String mensaje) {
        super(mensaje);
        this.docenteId = docenteId;
        this.disponible = disponible;
    }

    public UUID getDocenteId() {
        return docenteId;
    }

    public boolean isDisponible() {
        return disponible;
    }
}
