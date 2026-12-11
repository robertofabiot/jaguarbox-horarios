package org.uam.sistemahorarios.scheduler;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Configuracion;
import org.uam.sistemahorarios.entity.Notificacion;
import org.uam.sistemahorarios.enums.EstadoClase;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.NotificacionRepository;
import org.uam.sistemahorarios.service.ConfiguracionService;

@Component
@RequiredArgsConstructor
public class NotificacionScheduler {

    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final NotificacionRepository notificacionRepository;
    private final ConfiguracionService configuracionService;

    // Cada hora. La primera revisión espera un minuto: si corre al arrancar, compite con
    // DataSeeder por crear la fila de configuración y uno de los dos falla por llave duplicada.
    @Scheduled(fixedRate = 3600000, initialDelay = 60000)
    @Transactional
    public void revisarClasesEnviadas() {
        Configuracion config = configuracionService.obtenerConfiguracion();
        int dias = config.getDiasAlertaEnviado();
        
        LocalDateTime limite = LocalDateTime.now().minusDays(dias);
        
        List<ClaseProgramada> clasesRetrasadas = claseProgramadaRepository.findAll().stream()
                .filter(c -> c.getEstado() == EstadoClase.ENVIADO)
                .filter(c -> c.getFechaActualizacion().isBefore(limite))
                .collect(Collectors.toList());
                
        // Agrupar por Carrera
        Map<String, Long> countPorCarrera = clasesRetrasadas.stream()
                .flatMap(c -> c.getCarreras().stream())
                .collect(Collectors.groupingBy(Carrera::getNombre, Collectors.counting()));
                
        for (Map.Entry<String, Long> entry : countPorCarrera.entrySet()) {
            String carreraNombre = entry.getKey();
            Long cantidad = entry.getValue();
            
            String mensaje = String.format(
                "Hay %d clases de %s que llevan en estado ENVIADO más de %d días. Te sugerimos contactar a la Sala de Docentes.",
                cantidad, carreraNombre, dias
            );
            
            // Evitar duplicados si ya hay una notificacion identica no leida
            if (!notificacionRepository.existsByMensajeAndLeidaFalse(mensaje)) {
                Notificacion notificacion = new Notificacion();
                notificacion.setMensaje(mensaje);
                notificacionRepository.save(notificacion);
            }
        }
    }
}
