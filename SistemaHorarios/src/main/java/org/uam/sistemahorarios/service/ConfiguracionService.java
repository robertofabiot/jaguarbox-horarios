package org.uam.sistemahorarios.service;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.ConfiguracionRequest;
import org.uam.sistemahorarios.entity.Configuracion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.ConfiguracionRepository;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;

@Service
@RequiredArgsConstructor
public class ConfiguracionService {

    private final ConfiguracionRepository configuracionRepository;
    private final PeriodoAcademicoRepository periodoAcademicoRepository;

    /** Si todavía no se eligió un período activo, toma el más reciente. */
    @Transactional
    public Configuracion obtenerConfiguracion() {
        Configuracion config = configuracionRepository.findById(1L).orElseGet(Configuracion::new);
        if (config.getPeriodoActivo() == null) {
            periodoAcademicoRepository.findFirstByOrderByFechaInicioDesc().ifPresent(config::setPeriodoActivo);
            return configuracionRepository.save(config);
        }
        return config;
    }

    @Transactional
    public Configuracion actualizarConfiguracion(ConfiguracionRequest request) {
        Configuracion config = obtenerConfiguracion();
        config.setDiasAlertaEnviado(request.diasAlertaEnviado());
        return configuracionRepository.save(config);
    }

    @Transactional
    public Configuracion elegirPeriodoActivo(UUID periodoId) {
        PeriodoAcademico periodo = periodoAcademicoRepository.findById(periodoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("PeriodoAcademico no encontrado: " + periodoId));
        Configuracion config = obtenerConfiguracion();
        config.setPeriodoActivo(periodo);
        return configuracionRepository.save(config);
    }
}
