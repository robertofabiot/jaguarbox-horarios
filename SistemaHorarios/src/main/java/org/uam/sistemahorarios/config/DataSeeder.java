package org.uam.sistemahorarios.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;
import org.uam.sistemahorarios.repository.UsuarioRepository;
import java.time.LocalDate;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PeriodoAcademicoRepository periodoAcademicoRepository;
    private final HorarioVersionRepository horarioVersionRepository;

    public DataSeeder(UsuarioRepository usuarioRepository, PeriodoAcademicoRepository periodoAcademicoRepository, HorarioVersionRepository horarioVersionRepository) {
        this.usuarioRepository = usuarioRepository;
        this.periodoAcademicoRepository = periodoAcademicoRepository;
        this.horarioVersionRepository = horarioVersionRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (usuarioRepository.count() == 0) {
            Usuario usuario = new Usuario();
            usuario.setNombreCompleto("Admin Sistema");
            usuario.setCorreo("admin@uam.edu.ni");
            usuario.setPasswordHash("dummy"); // No login implemented yet
            usuarioRepository.save(usuario);

            PeriodoAcademico periodo = new PeriodoAcademico();
            periodo.setNombre("Semestre I - 2027");
            periodo.setFechaInicio(LocalDate.now());
            periodo.setFechaFin(LocalDate.now().plusMonths(6));
            periodoAcademicoRepository.save(periodo);

            HorarioVersion version = new HorarioVersion();
            version.setUsuario(usuario);
            version.setPeriodoAcademico(periodo);
            version.setNumeroVersion(1);
            version.setEstado(org.uam.sistemahorarios.enums.EstadoVersion.BORRADOR);
            version.setObservaciones("Versión inicial autogenerada");
            horarioVersionRepository.save(version);
            
            System.out.println("=== DATOS INICIALES CREADOS (Usuario, Periodo, Versión 1) ===");
        }
    }
}
