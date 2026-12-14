package org.uam.sistemahorarios.dto;

import java.util.List;

public record DocenteNoDisponibleConClases(DocenteResumen docente, List<ClaseDeDocenteNoDisponible> clases) {
}
