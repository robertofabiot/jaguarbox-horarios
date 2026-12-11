package org.uam.sistemahorarios.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.dto.DisponibilidadDocenteRequest;
import org.uam.sistemahorarios.dto.PeriodoAcademicoRequest;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.service.DocentesDelPeriodo;
import org.uam.sistemahorarios.service.PeriodoAcademicoService;

@RestController
@RequestMapping("/api/periodos-academicos")
@RequiredArgsConstructor
public class PeriodoAcademicoController {
    private final PeriodoAcademicoService periodoAcademicoService;
    private final DocentesDelPeriodo docentesDelPeriodo;

    @GetMapping
    public List<PeriodoAcademico> listar() {
        return periodoAcademicoService.listar();
    }

    @GetMapping("/activo")
    public PeriodoAcademico activo() {
        return periodoAcademicoService.activo();
    }

    @GetMapping("/{id}")
    public PeriodoAcademico obtener(@PathVariable UUID id) {
        return periodoAcademicoService.obtener(id);
    }

    @PostMapping
    public PeriodoAcademico crear(@Valid @RequestBody PeriodoAcademicoRequest request) {
        return periodoAcademicoService.crear(request);
    }

    @PutMapping("/{id}")
    public PeriodoAcademico actualizar(@PathVariable UUID id, @Valid @RequestBody PeriodoAcademicoRequest request) {
        return periodoAcademicoService.actualizar(id, request);
    }

    /** Marca a un docente disponible o no disponible en el período. Solo el administrador. */
    @PutMapping("/{id}/docentes/{docenteId}")
    public ResponseEntity<Void> marcarDisponibilidad(@PathVariable UUID id, @PathVariable UUID docenteId,
                                                     @Valid @RequestBody DisponibilidadDocenteRequest request) {
        docentesDelPeriodo.marcar(id, docenteId, request.disponible());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        periodoAcademicoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
