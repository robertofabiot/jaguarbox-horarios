package org.uam.sistemahorarios.dto;

import java.util.List;

public record ResumenImportacionDocentes(
        String periodo,
        boolean confirmada,
        List<DocenteResumen> nuevos,
        List<DocenteResumen> actualizados,
        List<DocenteResumen> sinCambios,
        List<DocenteResumen> noDisponibles,
        List<DocenteNoDisponibleConClases> noDisponiblesConClases,
        List<ErrorDeFila> errores
) {
}
