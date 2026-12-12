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
import org.uam.sistemahorarios.dto.OfertaExternaRequest;
import org.uam.sistemahorarios.entity.OfertaExterna;
import org.uam.sistemahorarios.service.OfertaExternaService;

@RestController
@RequestMapping("/api/ofertas-externas")
@RequiredArgsConstructor
public class OfertaExternaController {
    private final OfertaExternaService service;

    @GetMapping
    public List<OfertaExterna> listar(@RequestParam UUID periodoId, @RequestParam UUID carreraId) {
        return service.listar(periodoId, carreraId);
    }

    @PostMapping
    public OfertaExterna crear(@Valid @RequestBody OfertaExternaRequest request) {
        return service.crear(request);
    }

    @PutMapping("/{id}")
    public OfertaExterna actualizar(@PathVariable UUID id, @Valid @RequestBody OfertaExternaRequest request) {
        return service.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
