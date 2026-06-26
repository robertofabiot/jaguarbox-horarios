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
import org.uam.sistemahorarios.entity.Salon;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.SalonRepository;

@RestController
@RequestMapping("/api/salones")
@RequiredArgsConstructor
public class SalonController {
    private final SalonRepository repository;

    @GetMapping
    public List<Salon> listar() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Salon obtener(@PathVariable UUID id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Salon no encontrado: " + id));
    }

    @PostMapping
    public Salon crear(@Valid @RequestBody Salon request) {
        return repository.save(request);
    }

    @PutMapping("/{id}")
    public Salon actualizar(@PathVariable UUID id, @Valid @RequestBody Salon request) {
        Salon entity = obtener(id);
        entity.setCodigo(request.getCodigo());
        entity.setEdificio(request.getEdificio());
        entity.setCapacidad(request.getCapacidad());
        entity.setTipo(request.getTipo());
        return repository.save(entity);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        repository.delete(obtener(id));
        return ResponseEntity.noContent().build();
    }
}
