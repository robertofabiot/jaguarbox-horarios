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
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.CarreraRepository;

@RestController
@RequestMapping("/api/carreras")
@RequiredArgsConstructor
public class CarreraController {
    private final CarreraRepository repository;

    @GetMapping
    public List<Carrera> listar() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Carrera obtener(@PathVariable UUID id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Carrera no encontrada: " + id));
    }

    @PostMapping
    public Carrera crear(@Valid @RequestBody Carrera request) {
        return repository.save(request);
    }

    @PutMapping("/{id}")
    public Carrera actualizar(@PathVariable UUID id, @Valid @RequestBody Carrera request) {
        Carrera entity = obtener(id);
        entity.setNombre(request.getNombre());
        entity.setDescripcion(request.getDescripcion());
        entity.setCodigo(request.getCodigo());
        entity.setSemestre(request.getSemestre());
        return repository.save(entity);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        repository.delete(obtener(id));
        return ResponseEntity.noContent().build();
    }
}
