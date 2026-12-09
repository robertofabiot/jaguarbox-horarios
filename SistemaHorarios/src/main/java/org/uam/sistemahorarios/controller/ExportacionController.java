package org.uam.sistemahorarios.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.uam.sistemahorarios.dto.ExportacionRequest;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.Exportacion;
import org.uam.sistemahorarios.service.ExportacionService;

@RestController
@RequestMapping("/api/exportaciones")
@RequiredArgsConstructor
public class ExportacionController {
    private final ExportacionService service;

    @GetMapping
    public List<Exportacion> listar(@RequestParam(required = false) UUID horarioVersionId) {
        return service.listar(horarioVersionId);
    }

    @GetMapping("/{id}")
    public Exportacion obtener(@PathVariable UUID id) {
        return service.obtener(id);
    }

    @PostMapping
    public Exportacion registrar(@Valid @RequestBody ExportacionRequest request) {
        return service.registrar(request);
    }

    @GetMapping("/{horarioVersionId}/validacion")
    public ValidacionResultado validar(
            @PathVariable UUID horarioVersionId,
            @RequestParam UUID carreraId) {
        return service.validar(horarioVersionId, carreraId);
    }

    @GetMapping("/{horarioVersionId}/archivo")
    public ResponseEntity<byte[]> descargar(
            @PathVariable UUID horarioVersionId,
            @RequestParam(required = true) UUID carreraId) {
        byte[] archivo = service.generarArchivo(horarioVersionId, carreraId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=documentoParaSalaDocente.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(archivo);
    }

    @PostMapping("/importar-revision")
    public ResponseEntity<Void> importarRevision(@RequestParam("archivo") MultipartFile archivo) {
        service.importarRevision(archivo);
        return ResponseEntity.noContent().build();
    }
}

