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
import org.uam.sistemahorarios.dto.AsignacionAulaRequest;
import org.uam.sistemahorarios.entity.AsignacionAula;
import org.uam.sistemahorarios.service.AsignacionAulaService;

@RestController
@RequestMapping("/api/asignaciones-aula")
@RequiredArgsConstructor
public class AsignacionAulaController {
    private final AsignacionAulaService service;

    @GetMapping
    public List<AsignacionAula> listar(@RequestParam(required = false) UUID sesionClaseId) {
        return service.listar(sesionClaseId);
    }

    @GetMapping("/{id}")
    public AsignacionAula obtener(@PathVariable UUID id) {
        return service.obtener(id);
    }

    @PostMapping
    public AsignacionAula crear(@Valid @RequestBody AsignacionAulaRequest request) {
        return service.crear(request);
    }

    @PutMapping("/{id}")
    public AsignacionAula actualizar(@PathVariable UUID id, @Valid @RequestBody AsignacionAulaRequest request) {
        return service.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
