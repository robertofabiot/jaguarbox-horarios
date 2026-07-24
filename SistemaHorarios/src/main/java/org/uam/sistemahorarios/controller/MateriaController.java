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
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.MateriaRepository;

@RestController
@RequestMapping("/api/materias")
@RequiredArgsConstructor
public class MateriaController {
    private final MateriaRepository repository;

    @GetMapping
    public List<Materia> listar(@RequestParam(required = false) Integer nivelAcademico) {
        if (nivelAcademico != null) {
            return repository.findByNivelAcademicoOrderByNombreAsc(nivelAcademico);
        }
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Materia obtener(@PathVariable UUID id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Materia no encontrada: " + id));
    }

    @PostMapping
    public Materia crear(@Valid @RequestBody Materia request) {
        return repository.save(request);
    }

    @PutMapping("/{id}")
    public Materia actualizar(@PathVariable UUID id, @Valid @RequestBody Materia request) {
        Materia entity = obtener(id);
        entity.setCodigo(request.getCodigo());
        entity.setNombre(request.getNombre());
        entity.setHorasSemanales(request.getHorasSemanales());
        entity.setHorasTotales(request.getHorasTotales());
        entity.setModalidadTentativa(request.getModalidadTentativa());
        entity.setEsIntocable(request.getEsIntocable());
        entity.setNivelAcademico(request.getNivelAcademico());
        return repository.save(entity);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        repository.delete(obtener(id));
        return ResponseEntity.noContent().build();
    }
}
