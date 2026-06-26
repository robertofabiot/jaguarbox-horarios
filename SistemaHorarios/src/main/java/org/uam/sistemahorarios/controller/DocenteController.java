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
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.DocenteRepository;

@RestController
@RequestMapping("/api/docentes")
@RequiredArgsConstructor
public class DocenteController {
    private final DocenteRepository repository;

    @GetMapping
    public List<Docente> listar() {
        return repository.findAll();
    }

    @GetMapping("/activos")
    public List<Docente> activos() {
        return repository.findByActivoTrueOrderByApellidosAscNombresAsc();
    }

    @GetMapping("/{id}")
    public Docente obtener(@PathVariable UUID id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Docente no encontrado: " + id));
    }

    @PostMapping
    public Docente crear(@Valid @RequestBody Docente request) {
        return repository.save(request);
    }

    @PutMapping("/{id}")
    public Docente actualizar(@PathVariable UUID id, @Valid @RequestBody Docente request) {
        Docente entity = obtener(id);
        entity.setNombres(request.getNombres());
        entity.setApellidos(request.getApellidos());
        entity.setCorreoInstitucional(request.getCorreoInstitucional());
        entity.setTelefono(request.getTelefono());
        entity.setActivo(request.getActivo());
        entity.setExpDocente(request.getExpDocente());
        entity.setExpLaboral(request.getExpLaboral());
        entity.setUltimoGradoAcad(request.getUltimoGradoAcad());
        entity.setEstadoCivil(request.getEstadoCivil());
        entity.setDomicilio(request.getDomicilio());
        entity.setSexo(request.getSexo());
        return repository.save(entity);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable UUID id) {
        repository.delete(obtener(id));
        return ResponseEntity.noContent().build();
    }
}
