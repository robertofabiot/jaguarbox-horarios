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
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;

@RestController
@RequestMapping("/api/periodos-academicos")
@RequiredArgsConstructor
public class PeriodoAcademicoController {
    private final PeriodoAcademicoRepository repository;

    @GetMapping
    public List<PeriodoAcademico> listar() {
        return repository.findAll();
    }

    @GetMapping("/activo")
    public PeriodoAcademico activo() {
        return repository.findFirstByActivoTrueOrderByFechaInicioDesc()
                .orElseThrow(() -> new RecursoNoEncontradoException("No hay periodo academico activo."));
    }

    @GetMapping("/{id}")
    public PeriodoAcademico obtener(@PathVariable UUID id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("PeriodoAcademico no encontrado: " + id));
    }

    @PostMapping
    public PeriodoAcademico crear(@Valid @RequestBody PeriodoAcademico request) {
        return repository.save(request);
    }

    @PutMapping("/{id}")
    public PeriodoAcademico actualizar(@PathVariable UUID id, @Valid @RequestBody PeriodoAcademico request) {
        PeriodoAcademico entity = obtener(id);
        entity.setNombre(request.getNombre());
        entity.setFechaInicio(request.getFechaInicio());
        entity.setFechaFin(request.getFechaFin());
        entity.setActivo(request.getActivo());
        return repository.save(entity);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        repository.delete(obtener(id));
        return ResponseEntity.noContent().build();
    }
}
