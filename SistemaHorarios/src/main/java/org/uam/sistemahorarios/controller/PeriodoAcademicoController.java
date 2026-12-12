package org.uam.sistemahorarios.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.uam.sistemahorarios.dto.DisponibilidadDocenteRequest;
import org.uam.sistemahorarios.dto.PeriodoAcademicoRequest;
import org.uam.sistemahorarios.dto.ResumenImportacionDocentes;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.service.DocentesDelPeriodo;
import org.uam.sistemahorarios.service.ImportacionDocentesService;
import org.uam.sistemahorarios.service.PeriodoAcademicoService;

@RestController
@RequestMapping("/api/periodos-academicos")
@RequiredArgsConstructor
public class PeriodoAcademicoController {
    private final PeriodoAcademicoService periodoAcademicoService;
    private final DocentesDelPeriodo docentesDelPeriodo;
    private final ImportacionDocentesService importacionDocentesService;

    @GetMapping
    public List<PeriodoAcademico> listar() {
        return periodoAcademicoService.listar();
    }

    @GetMapping("/activo")
    public PeriodoAcademico activo() {
        return periodoAcademicoService.activo();
    }

    /** La plantilla .xlsx de la lista de docentes. */
    @GetMapping("/docentes/plantilla")
    public ResponseEntity<byte[]> plantillaDeDocentes() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("plantilla-docentes.xlsx").build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(importacionDocentesService.plantilla());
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

    /**
     * Revisa la lista de docentes del período sin guardar nada o, con confirmar=true, la aplica.
     * Solo el administrador.
     */
    @PostMapping("/{id}/docentes/importar")
    public ResumenImportacionDocentes importarDocentes(@PathVariable UUID id,
                                                       @RequestParam("archivo") MultipartFile archivo,
                                                       @RequestParam(defaultValue = "false") boolean confirmar) {
        return confirmar
                ? importacionDocentesService.confirmar(id, archivo)
                : importacionDocentesService.revisar(id, archivo);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        periodoAcademicoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
