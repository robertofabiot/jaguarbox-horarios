package org.uam.sistemahorarios.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.Configuracion;
import org.uam.sistemahorarios.repository.ConfiguracionRepository;

@Service
@RequiredArgsConstructor
public class ConfiguracionService {

    private final ConfiguracionRepository configuracionRepository;

    public Configuracion obtenerConfiguracion() {
        return configuracionRepository.findById(1L).orElseGet(() -> {
            Configuracion config = new Configuracion();
            return configuracionRepository.save(config);
        });
    }

    @Transactional
    public Configuracion actualizarConfiguracion(Configuracion nuevosDatos) {
        Configuracion config = obtenerConfiguracion();
        config.setDiasAlertaEnviado(nuevosDatos.getDiasAlertaEnviado());
        config.setPeriodoAcademico(nuevosDatos.getPeriodoAcademico());
        config.setFechaInicio(nuevosDatos.getFechaInicio());
        config.setFechaFin(nuevosDatos.getFechaFin());
        return configuracionRepository.save(config);
    }
}
