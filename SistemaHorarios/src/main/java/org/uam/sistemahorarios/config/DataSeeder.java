package org.uam.sistemahorarios.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.Usuario;
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.enums.EstadoCivil;
import org.uam.sistemahorarios.enums.GradoAcademico;
import org.uam.sistemahorarios.enums.Sexo;
import org.uam.sistemahorarios.enums.Modalidad;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.uam.sistemahorarios.repository.PeriodoAcademicoRepository;
import org.uam.sistemahorarios.repository.UsuarioRepository;
import org.uam.sistemahorarios.repository.DocenteRepository;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.MateriaRepository;
import java.time.LocalDate;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PeriodoAcademicoRepository periodoAcademicoRepository;
    private final HorarioVersionRepository horarioVersionRepository;
    private final DocenteRepository docenteRepository;
    private final CarreraRepository carreraRepository;
    private final MateriaRepository materiaRepository;

    public DataSeeder(UsuarioRepository usuarioRepository, PeriodoAcademicoRepository periodoAcademicoRepository, HorarioVersionRepository horarioVersionRepository, DocenteRepository docenteRepository, CarreraRepository carreraRepository, MateriaRepository materiaRepository) {
        this.usuarioRepository = usuarioRepository;
        this.periodoAcademicoRepository = periodoAcademicoRepository;
        this.horarioVersionRepository = horarioVersionRepository;
        this.docenteRepository = docenteRepository;
        this.carreraRepository = carreraRepository;
        this.materiaRepository = materiaRepository;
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

        if (docenteRepository.count() == 0) {
            Docente docente = new Docente();
            docente.setNombres("Juan");
            docente.setApellidos("Pérez");
            docente.setCorreoInstitucional("jperez@uam.edu.ni");
            docente.setTelefono("8888-8888");
            docente.setExpDocente(5);
            docente.setExpLaboral(5);
            docente.setUltimoGradoAcad(GradoAcademico.MAESTRIA);
            docente.setEstadoCivil(EstadoCivil.CASADO);
            docente.setSexo(Sexo.MASCULINO);
            docenteRepository.save(docente);
        }

        if (carreraRepository.count() == 0) {
            Carrera ind = new Carrera();
            ind.setNombre("Ingeniería Industrial");
            ind.setCodigo("IND");
            ind.setSemestre(1);
            carreraRepository.save(ind);

            Carrera sis = new Carrera();
            sis.setNombre("Ingeniería en Sistemas");
            sis.setCodigo("SIS");
            sis.setSemestre(1);
            carreraRepository.save(sis);
        }

        if (materiaRepository.count() == 0) {
            Materia prog = new Materia();
            prog.setNombre("Programación");
            prog.setCodigo("PROG101");
            prog.setHorasRequeridas(4);
            prog.setModalidadTentativa(Modalidad.PRESENCIAL);
            prog.setNivelAcademico(1);
            materiaRepository.save(prog);

            Materia calc = new Materia();
            calc.setNombre("Cálculo");
            calc.setCodigo("CALC101");
            calc.setHorasRequeridas(4);
            calc.setModalidadTentativa(Modalidad.PRESENCIAL);
            calc.setNivelAcademico(1);
            materiaRepository.save(calc);

            Materia dis = new Materia();
            dis.setNombre("Diseño de Planta");
            dis.setCodigo("DIS101");
            dis.setHorasRequeridas(4);
            dis.setModalidadTentativa(Modalidad.PRESENCIAL);
            dis.setNivelAcademico(5);
            materiaRepository.save(dis);
        }
    }
}
