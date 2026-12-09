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
import org.uam.sistemahorarios.entity.Facultad;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.FacultadRepository;

@RestController
@RequestMapping("/api/facultades")
@RequiredArgsConstructor
public class FacultadController {
    private final FacultadRepository repository;

    @GetMapping
    public List<Facultad> listar() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Facultad obtener(@PathVariable UUID id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Facultad no encontrada: " + id));
    }

    @PostMapping
    public Facultad crear(@Valid @RequestBody Facultad request) {
        request.setId(null);
        return repository.save(request);
    }

    @PutMapping("/{id}")
    public Facultad actualizar(@PathVariable UUID id, @Valid @RequestBody Facultad request) {
        Facultad entity = obtener(id);
        entity.setNombre(request.getNombre());
        entity.setCodigo(request.getCodigo());
        return repository.save(entity);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        repository.delete(obtener(id));
        return ResponseEntity.noContent().build();
    }
}
