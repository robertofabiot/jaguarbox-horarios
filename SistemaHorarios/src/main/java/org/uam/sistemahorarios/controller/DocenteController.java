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
import org.uam.sistemahorarios.dto.ColorDocenteRequest;
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.service.DocenteService;

@RestController
@RequestMapping("/api/docentes")
@RequiredArgsConstructor
public class DocenteController {
    private final DocenteService docenteService;

    /**
     * Con carreraId, primero los docentes que ya dieron clase en esa carrera.
     */
    @GetMapping
    public List<Docente> listar(@RequestParam(required = false) UUID carreraId) {
        return docenteService.listar(carreraId);
    }

    @GetMapping("/activos")
    public List<Docente> activos() {
        return docenteService.ordenados();
    }

    @GetMapping("/{id}")
    public Docente obtener(@PathVariable UUID id) {
        return docenteService.consultar(id);
    }

    @PostMapping
    public Docente crear(@Valid @RequestBody Docente request) {
        return docenteService.crear(request);
    }

    @PutMapping("/{id}")
    public Docente actualizar(@PathVariable UUID id, @Valid @RequestBody Docente request) {
        return docenteService.actualizar(id, request);
    }

    /** Cambia el color del docente. Con {"color": null} vuelve al color calculado. */
    @PutMapping("/{id}/color")
    public Docente cambiarColor(@PathVariable UUID id, @Valid @RequestBody ColorDocenteRequest request) {
        return docenteService.cambiarColor(id, request.color());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        docenteService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
