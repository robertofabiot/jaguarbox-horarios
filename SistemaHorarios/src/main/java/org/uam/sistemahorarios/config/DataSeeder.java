package org.uam.sistemahorarios.config;

import java.security.SecureRandom;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.entity.*;
import org.uam.sistemahorarios.enums.*;
import org.uam.sistemahorarios.repository.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UsuarioRepository usuarioRepository;
    private final PeriodoAcademicoRepository periodoAcademicoRepository;
    private final HorarioVersionRepository horarioVersionRepository;
    private final DocenteRepository docenteRepository;
    private final CarreraRepository carreraRepository;
    private final MateriaRepository materiaRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final SalonRepository salonRepository;
    private final FacultadRepository facultadRepository;
    private final ConfiguracionRepository configuracionRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminCorreo;
    private final String passwordConfigurada;
    private String passwordSembrada;

    public DataSeeder(UsuarioRepository usuarioRepository, PeriodoAcademicoRepository periodoAcademicoRepository, HorarioVersionRepository horarioVersionRepository, DocenteRepository docenteRepository, CarreraRepository carreraRepository, MateriaRepository materiaRepository, ClaseProgramadaRepository claseProgramadaRepository,
                      SalonRepository salonRepository,
                      FacultadRepository facultadRepository,
                      ConfiguracionRepository configuracionRepository,
                      PasswordEncoder passwordEncoder,
                      @Value("${app.seed.admin-correo}") String adminCorreo,
                      @Value("${app.seed.password:}") String passwordConfigurada) {
        this.usuarioRepository = usuarioRepository;
        this.periodoAcademicoRepository = periodoAcademicoRepository;
        this.horarioVersionRepository = horarioVersionRepository;
        this.docenteRepository = docenteRepository;
        this.carreraRepository = carreraRepository;
        this.materiaRepository = materiaRepository;
        this.claseProgramadaRepository = claseProgramadaRepository;
        this.salonRepository = salonRepository;
        this.facultadRepository = facultadRepository;
        this.configuracionRepository = configuracionRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminCorreo = adminCorreo;
        this.passwordConfigurada = passwordConfigurada;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (usuarioRepository.count() == 0) {
            Usuario usuario = new Usuario();
            usuario.setNombreCompleto("Admin Sistema");
            usuario.setCorreo(adminCorreo);
            usuario.setRol(Rol.ADMINISTRADOR);
            usuario.setPasswordHash(passwordEncoder.encode(passwordSembrada()));
            usuarioRepository.save(usuario);

            PeriodoAcademico periodo = new PeriodoAcademico();
            periodo.setAnio(2027);
            periodo.setSemestre(1);
            periodo.setNombre(PeriodoAcademico.nombrePara(2027, 1));
            periodo.setFechaInicio(LocalDate.now());
            periodo.setFechaFin(LocalDate.now().plusMonths(6));
            periodoAcademicoRepository.save(periodo);

            Configuracion configuracion = new Configuracion();
            configuracion.setPeriodoActivo(periodo);
            configuracionRepository.save(configuracion);

            System.out.println("=== DATOS INICIALES CREADOS (Usuario, Periodo) ===");
        }

        if (salonRepository.count() == 0) {
            salonRepository.save(salon("A-101", "Edificio A", 40, TipoSalon.AULA_NORMAL));
            salonRepository.save(salon("A-102", "Edificio A", 30, TipoSalon.AULA_NORMAL));
            salonRepository.save(salon("LAB-1", "Edificio B", 25, TipoSalon.LABORATORIO));
            salonRepository.save(salon("AUD-1", "Edificio C", 120, TipoSalon.AUDITORIO));
            System.out.println("=== SALONES DE EJEMPLO CREADOS ===");
        }

        Docente docente1 = null;
        Docente docente2 = null;
        if (docenteRepository.count() == 0) {
            docente1 = new Docente();
            docente1.setNombres("Juan");
            docente1.setApellidos("Pérez");
            docente1.setCorreoInstitucional("jperez@uam.edu.ni");
            docente1.setTelefono("8888-8888");
            docente1.setExpDocente(5);
            docente1.setExpLaboral(5);
            docente1.setUltimoGradoAcad(GradoAcademico.MAESTRIA);
            docente1.setEstadoCivil(EstadoCivil.CASADO);
            docente1.setSexo(Sexo.MASCULINO);
            docente1 = docenteRepository.save(docente1);

            docente2 = new Docente();
            docente2.setNombres("Maria");
            docente2.setApellidos("Gomez");
            docente2.setCorreoInstitucional("mgomez@uam.edu.ni");
            docente2.setTelefono("7777-7777");
            docente2.setExpDocente(10);
            docente2.setExpLaboral(2);
            docente2.setUltimoGradoAcad(GradoAcademico.DOCTORADO);
            docente2.setEstadoCivil(EstadoCivil.SOLTERO);
            docente2.setSexo(Sexo.FEMENINO);
            docente2 = docenteRepository.save(docente2);
        } else {
            docente1 = docenteRepository.findAll().get(0);
            docente2 = docenteRepository.findAll().get(1);
        }

        Facultad fia;
        if (facultadRepository.count() == 0) {
            fia = new Facultad();
            fia.setNombre("Facultad de Ingeniería y Arquitectura");
            fia.setCodigo("FIA");
            fia = facultadRepository.save(fia);
        } else {
            fia = facultadRepository.findAll().get(0);
        }

        Carrera ind = null, sis = null;
        if (carreraRepository.count() == 0) {
            ind = new Carrera();
            ind.setNombre("Ingeniería Industrial");
            ind.setCodigo("IND");
            ind.setSemestre(1);
            ind.setFacultad(fia);
            ind = carreraRepository.save(ind);

            sis = new Carrera();
            sis.setNombre("Ingeniería en Sistemas");
            sis.setCodigo("SIS");
            sis.setSemestre(1);
            sis.setFacultad(fia);
            sis = carreraRepository.save(sis);
        } else {
            ind = carreraRepository.findAll().get(0);
            sis = carreraRepository.findAll().get(1);
        }

        // Cada carrera-semestre tiene su versión 1 en el período activo.
        HorarioVersion versionInd = null;
        HorarioVersion versionSis = null;
        PeriodoAcademico periodoActivo = configuracionRepository.findById(1L)
                .map(Configuracion::getPeriodoActivo)
                .orElse(null);
        if (periodoActivo != null) {
            if (horarioVersionRepository.count() == 0) {
                Usuario admin = usuarioRepository.findFirstByRolOrderByFechaCreacionAsc(Rol.ADMINISTRADOR).orElseThrow();
                versionInd = horarioVersionRepository.save(versionInicial(admin, periodoActivo, ind));
                versionSis = horarioVersionRepository.save(versionInicial(admin, periodoActivo, sis));
            } else {
                versionInd = horarioVersionRepository
                        .findFirstByPeriodoAcademicoIdAndCarreraIdOrderByNumeroVersionDesc(periodoActivo.getId(), ind.getId())
                        .orElse(null);
                versionSis = horarioVersionRepository
                        .findFirstByPeriodoAcademicoIdAndCarreraIdOrderByNumeroVersionDesc(periodoActivo.getId(), sis.getId())
                        .orElse(null);
            }
        }

        // Un usuario de cada rol para desarrollo, con la misma contraseña que el administrador.
        usuarioDeEjemplo("Decano FIA", "decano@uam.edu.ni", Rol.DECANO, fia, null);
        Usuario coordinadorSis = usuarioDeEjemplo("Coordinador de Sistemas", "coordinador.sis@uam.edu.ni",
                Rol.COORDINADOR, fia, "SIS");
        Usuario coordinadorInd = usuarioDeEjemplo("Coordinador de Industrial", "coordinador.ind@uam.edu.ni",
                Rol.COORDINADOR, fia, "IND");

        Materia prog = null, calc = null, dis = null, fis = null;
        if (materiaRepository.count() == 0) {
            prog = new Materia();
            prog.setNombre("Programación");
            prog.setCodigo("PROG101");
            prog.setHorasSemanales(4);
            prog.setHorasTotales(64);
            prog.setModalidadTentativa(Modalidad.PRESENCIAL);
            prog.setNivelAcademico(1);
            prog.getCarreras().addAll(Set.of(sis));
            prog = materiaRepository.save(prog);

            calc = new Materia();
            calc.setNombre("Cálculo");
            calc.setCodigo("CALC101");
            calc.setHorasSemanales(4);
            calc.setHorasTotales(64);
            calc.setModalidadTentativa(Modalidad.PRESENCIAL);
            calc.setNivelAcademico(1);
            calc.getCarreras().addAll(Set.of(ind, sis));
            calc = materiaRepository.save(calc);

            dis = new Materia();
            dis.setNombre("Diseño de Planta");
            dis.setCodigo("DIS101");
            dis.setHorasSemanales(4);
            dis.setHorasTotales(64);
            dis.setModalidadTentativa(Modalidad.PRESENCIAL);
            dis.setNivelAcademico(5);
            dis.getCarreras().addAll(Set.of(ind));
            dis = materiaRepository.save(dis);

            fis = new Materia();
            fis.setNombre("Física General");
            fis.setCodigo("FIS101");
            fis.setHorasSemanales(4);
            fis.setHorasTotales(64);
            fis.setModalidadTentativa(Modalidad.PRESENCIAL);
            fis.setNivelAcademico(1);
            fis.getCarreras().addAll(Set.of(ind, sis));
            fis = materiaRepository.save(fis);
        } else {
            prog = materiaRepository.findAll().get(0);
            calc = materiaRepository.findAll().get(1);
            dis = materiaRepository.findAll().get(2);
            if (materiaRepository.count() > 3) {
                fis = materiaRepository.findAll().get(3);
            } else {
                fis = prog; // fallback
            }
        }

        // Cada clase va a la versión de la carrera de quien la creó.
        if (claseProgramadaRepository.count() == 0 && versionInd != null && versionSis != null) {
            // 1. Clase Compartida (Ambas carreras)
            ClaseProgramada clase1 = new ClaseProgramada();
            clase1.setHorarioVersion(versionSis);
            clase1.setDocente(docente1);
            clase1.setMateria(calc);
            clase1.setGrupo(new Grupo(1, null));
            clase1.setModalidadAsignada(Modalidad.PRESENCIAL);
            clase1.setCreadoPor(coordinadorSis);
            clase1.registrarEdicion(coordinadorSis);
            clase1.getCarreras().add(ind);
            clase1.getCarreras().add(sis);
            
            SesionClase s1 = new SesionClase();
            s1.setDiaSemana(DiaSemana.LUNES);
            s1.setHoraInicio(LocalTime.of(8, 0));
            s1.setHoraFin(LocalTime.of(10, 0));
            clase1.agregarSesion(s1);
            
            SesionClase s2 = new SesionClase();
            s2.setDiaSemana(DiaSemana.MIERCOLES);
            s2.setHoraInicio(LocalTime.of(8, 0));
            s2.setHoraFin(LocalTime.of(10, 0));
            clase1.agregarSesion(s2);
            
            claseProgramadaRepository.save(clase1);

            // 2. Clase Específica (Solo Sistemas)
            ClaseProgramada clase2 = new ClaseProgramada();
            clase2.setHorarioVersion(versionSis);
            clase2.setDocente(docente2);
            clase2.setMateria(prog);
            clase2.setGrupo(new Grupo(1, null));
            clase2.setModalidadAsignada(Modalidad.VIRTUAL);
            clase2.setCreadoPor(coordinadorSis);
            clase2.registrarEdicion(coordinadorSis);
            clase2.getCarreras().add(sis);

            SesionClase s3 = new SesionClase();
            s3.setDiaSemana(DiaSemana.MARTES);
            s3.setHoraInicio(LocalTime.of(10, 0));
            s3.setHoraFin(LocalTime.of(12, 0));
            clase2.agregarSesion(s3);
            
            SesionClase s3_2 = new SesionClase();
            s3_2.setDiaSemana(DiaSemana.JUEVES);
            s3_2.setHoraInicio(LocalTime.of(10, 0));
            s3_2.setHoraFin(LocalTime.of(12, 0));
            clase2.agregarSesion(s3_2);
            
            claseProgramadaRepository.save(clase2);

            // 3. Clase Específica (Solo Industrial) que ocurre al MISMO TIEMPO que la clase2, pero con otro docente (Colisión de horas para el alumno pero no para el docente)
            ClaseProgramada clase3 = new ClaseProgramada();
            clase3.setHorarioVersion(versionInd);
            clase3.setDocente(docente1);
            clase3.setMateria(dis);
            clase3.setGrupo(new Grupo(1, null));
            clase3.setModalidadAsignada(Modalidad.PRESENCIAL);
            clase3.setCreadoPor(coordinadorInd);
            clase3.registrarEdicion(coordinadorInd);
            clase3.getCarreras().add(ind);

            SesionClase s4 = new SesionClase();
            s4.setDiaSemana(DiaSemana.MARTES);
            s4.setHoraInicio(LocalTime.of(10, 0));
            s4.setHoraFin(LocalTime.of(12, 0));
            clase3.agregarSesion(s4);
            
            SesionClase s4_2 = new SesionClase();
            s4_2.setDiaSemana(DiaSemana.VIERNES);
            s4_2.setHoraInicio(LocalTime.of(10, 0));
            s4_2.setHoraFin(LocalTime.of(12, 0));
            clase3.agregarSesion(s4_2);
            
            claseProgramadaRepository.save(clase3);

            // 4. Otra clase compartida para ver múltiples compartidas
            ClaseProgramada clase4 = new ClaseProgramada();
            clase4.setHorarioVersion(versionInd);
            clase4.setDocente(docente2);
            clase4.setMateria(fis);
            clase4.setGrupo(new Grupo(1, null));
            clase4.setModalidadAsignada(Modalidad.PRESENCIAL);
            clase4.setCreadoPor(coordinadorInd);
            clase4.registrarEdicion(coordinadorInd);
            clase4.getCarreras().add(ind);
            clase4.getCarreras().add(sis);

            SesionClase s5 = new SesionClase();
            s5.setDiaSemana(DiaSemana.JUEVES);
            s5.setHoraInicio(LocalTime.of(14, 0));
            s5.setHoraFin(LocalTime.of(16, 0));
            clase4.agregarSesion(s5);
            
            SesionClase s5_2 = new SesionClase();
            s5_2.setDiaSemana(DiaSemana.VIERNES);
            s5_2.setHoraInicio(LocalTime.of(14, 0));
            s5_2.setHoraFin(LocalTime.of(16, 0));
            clase4.agregarSesion(s5_2);
            
            claseProgramadaRepository.save(clase4);
            
            System.out.println("=== CLASES PROGRAMADAS DE PRUEBA CREADAS ===");
        }
    }

    private static Salon salon(String codigo, String edificio, int capacidad, TipoSalon tipo) {
        Salon salon = new Salon();
        salon.setCodigo(codigo);
        salon.setEdificio(edificio);
        salon.setCapacidad(capacidad);
        salon.setTipo(tipo);
        return salon;
    }

    private static HorarioVersion versionInicial(Usuario creador, PeriodoAcademico periodo, Carrera carrera) {
        HorarioVersion version = new HorarioVersion();
        version.setUsuario(creador);
        version.setModificadoPor(creador);
        version.setPeriodoAcademico(periodo);
        version.setCarrera(carrera);
        version.setNumeroVersion(1);
        version.setEstado(EstadoVersion.BORRADOR);
        version.setObservaciones("Versión inicial autogenerada");
        return version;
    }

    /**
     * Contraseña de los usuarios sembrados: la de SEED_PASSWORD o, si no se definió,
     * una aleatoria que se muestra una sola vez en el log.
     */
    private Usuario usuarioDeEjemplo(String nombre, String correo, Rol rol, Facultad facultad, String codigoCarrera) {
        return usuarioRepository.findByCorreoIgnoreCase(correo).orElseGet(() -> {
            Usuario usuario = new Usuario();
            usuario.setNombreCompleto(nombre);
            usuario.setCorreo(correo);
            usuario.setRol(rol);
            usuario.setFacultad(facultad);
            usuario.setCodigoCarrera(codigoCarrera);
            usuario.setPasswordHash(passwordEncoder.encode(passwordSembrada()));
            return usuarioRepository.save(usuario);
        });
    }

    private String passwordSembrada() {
        if (passwordSembrada == null) {
            if (passwordConfigurada != null && !passwordConfigurada.isBlank()) {
                passwordSembrada = passwordConfigurada;
            } else {
                byte[] bytes = new byte[12];
                new SecureRandom().nextBytes(bytes);
                passwordSembrada = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
                log.warn("No se definió SEED_PASSWORD. Contraseña generada para los usuarios de ejemplo: {}", passwordSembrada);
            }
        }
        return passwordSembrada;
    }
}
