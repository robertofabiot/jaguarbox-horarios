package org.uam.sistemahorarios.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.uam.sistemahorarios.entity.Notificacion;
import org.uam.sistemahorarios.service.NotificacionService;
import org.uam.sistemahorarios.scheduler.NotificacionScheduler;

@RestController
@RequestMapping("/api/notificaciones")
@RequiredArgsConstructor
public class NotificacionController {

    private final NotificacionService notificacionService;
    private final NotificacionScheduler notificacionScheduler;

    @GetMapping
    public List<Notificacion> listar() {
        return notificacionService.listarTodas();
    }

    @PutMapping("/{id}/leer")
    public ResponseEntity<Void> marcarLeida(@PathVariable UUID id) {
        notificacionService.marcarComoLeida(id);
        return ResponseEntity.noContent().build();
    }

    // Endpoint oculto para testing
    @PostMapping("/trigger")
    public ResponseEntity<String> forzarRevision() {
        notificacionScheduler.revisarClasesEnviadas();
        return ResponseEntity.ok("Revisión forzada ejecutada con éxito.");
    }
}
