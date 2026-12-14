package org.uam.sistemahorarios.dto;

import java.util.UUID;

/** Un docente en el resumen de una importación. El id es null mientras un docente nuevo no se confirma. */
public record DocenteResumen(UUID id, String nombreCompleto, String correoInstitucional) {
}
