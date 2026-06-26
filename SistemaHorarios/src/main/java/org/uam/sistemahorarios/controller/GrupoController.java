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
import org.uam.sistemahorarios.dto.GrupoRequest;
import org.uam.sistemahorarios.entity.Grupo;
import org.uam.sistemahorarios.repository.GrupoRepository;
import org.uam.sistemahorarios.service.GrupoService;

@RestController
@RequestMapping("/api/grupos")
@RequiredArgsConstructor
public class GrupoController {
    private final GrupoService grupoService;
    private final GrupoRepository grupoRepository;

    @GetMapping
    public List<Grupo> listar(@RequestParam(required = false) UUID carreraId, @RequestParam(required = false) Boolean activos) {
        if (carreraId != null) {
            return grupoRepository.findByCarreraIdOrderByNivelAcademicoAscCodigoAsc(carreraId);
        }
        if (Boolean.TRUE.equals(activos)) {
            return grupoRepository.findByActivoTrueOrderByNivelAcademicoAscCodigoAsc();
        }
        return grupoService.listar();
    }

    @GetMapping("/{id}")
    public Grupo obtener(@PathVariable UUID id) {
        return grupoService.obtener(id);
    }

    @PostMapping
    public Grupo crear(@Valid @RequestBody GrupoRequest request) {
        return grupoService.crear(request);
    }

    @PutMapping("/{id}")
    public Grupo actualizar(@PathVariable UUID id, @Valid @RequestBody GrupoRequest request) {
        return grupoService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        grupoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
