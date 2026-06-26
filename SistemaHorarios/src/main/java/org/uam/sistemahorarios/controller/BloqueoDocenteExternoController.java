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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.dto.BloqueoDocenteExternoRequest;
import org.uam.sistemahorarios.entity.BloqueoDocenteExterno;
import org.uam.sistemahorarios.service.BloqueoDocenteExternoService;

@RestController
@RequestMapping("/api/bloqueos-docente-externo")
@RequiredArgsConstructor
public class BloqueoDocenteExternoController {
    private final BloqueoDocenteExternoService service;

    @GetMapping
    public List<BloqueoDocenteExterno> listar(@RequestParam(required = false) UUID docenteId) {
        return service.listar(docenteId);
    }

    @GetMapping("/{id}")
    public BloqueoDocenteExterno obtener(@PathVariable UUID id) {
        return service.obtener(id);
    }

    @PostMapping
    public BloqueoDocenteExterno crear(@Valid @RequestBody BloqueoDocenteExternoRequest request) {
        return service.crear(request);
    }

    @PutMapping("/{id}")
    public BloqueoDocenteExterno actualizar(@PathVariable UUID id, @Valid @RequestBody BloqueoDocenteExternoRequest request) {
        return service.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
