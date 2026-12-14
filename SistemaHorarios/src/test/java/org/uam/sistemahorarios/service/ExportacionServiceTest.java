package org.uam.sistemahorarios.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.entity.Carrera;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.DiaSemana;
import org.uam.sistemahorarios.enums.EstadoClase;
import org.uam.sistemahorarios.enums.EstadoVersion;
import org.uam.sistemahorarios.enums.Modalidad;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.ExportacionRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;

class ExportacionServiceTest {

    private final HorarioVersionRepository horarioVersionRepository = mock(HorarioVersionRepository.class);
    private final ClaseProgramadaRepository claseProgramadaRepository = mock(ClaseProgramadaRepository.class);
    private final ReferenciaService referenciaService = mock(ReferenciaService.class);
    private final HorarioVersionService horarioVersionService = mock(HorarioVersionService.class);
    private final DocentesDelPeriodo docentesDelPeriodo = mock(DocentesDelPeriodo.class);
    private final ExportacionService service = new ExportacionService(
            mock(ExportacionRepository.class),
            horarioVersionRepository,
            claseProgramadaRepository,
            referenciaService,
            new ValidadorExportacionService(mock(ValidadorHorarioService.class), docentesDelPeriodo),
            new AccesoService(new UsuarioActualService()),
            horarioVersionService
    );

    private final HorarioVersion version = new HorarioVersion();
    private final Carrera carrera = new Carrera();

    @BeforeEach
    void setUp() {
        when(docentesDelPeriodo.disponible(any(), any())).thenReturn(true);
        version.setId(UUID.randomUUID());
        PeriodoAcademico periodo = new PeriodoAcademico();
        periodo.setAnio(2027);
        periodo.setSemestre(1);
        periodo.setNombre(PeriodoAcademico.nombrePara(2027, 1));
        periodo.setFechaInicio(LocalDate.of(2027, 3, 8));
        periodo.setFechaFin(LocalDate.of(2027, 7, 10));
        version.setPeriodoAcademico(periodo);
        version.setNumeroVersion(2);
        version.setEstado(EstadoVersion.EN_REVISION);
        carrera.setId(UUID.randomUUID());
        carrera.setNombre("Ingeniería en Sistemas");
        carrera.setSemestre(1);
        version.setCarrera(carrera);
        when(referenciaService.obtener(eq(horarioVersionRepository), anyString(), anyString())).thenReturn(version);
    }

    @Test
    void noGeneraElArchivoSiHayInconsistencias() {
        ClaseProgramada sinDocente = clase(null);
        when(claseProgramadaRepository.findDistinctByHorarioVersionId(version.getId())).thenReturn(List.of(sinDocente));

        assertThatThrownBy(() -> service.generarArchivo(version.getId()))
                .isInstanceOfSatisfying(ReglaHorarioException.class, exception ->
                        assertThat(exception.getMensajes()).extracting(ValidacionMensaje::codigo).contains("SIN_DOCENTE"));
        verify(claseProgramadaRepository, never()).saveAll(any());
        assertThat(sinDocente.getEstado()).isEqualTo(EstadoClase.REGISTRADO);
    }

    @Test
    void noExportaUnBorrador() {
        version.setEstado(EstadoVersion.BORRADOR);
        when(claseProgramadaRepository.findDistinctByHorarioVersionId(version.getId())).thenReturn(List.of());

        assertThatThrownBy(() -> service.generarArchivo(version.getId()))
                .isInstanceOfSatisfying(ReglaHorarioException.class, exception ->
                        assertThat(exception.getMensajes()).extracting(ValidacionMensaje::codigo)
                                .containsExactly("VERSION_EN_BORRADOR"));
        verify(horarioVersionService, never()).marcarExportada(any());
    }

    @Test
    void laValidacionAvisaQueUnaVersionAprobadaNoSeVuelveAExportar() {
        version.setEstado(EstadoVersion.APROBADA);
        when(claseProgramadaRepository.findDistinctByHorarioVersionId(version.getId())).thenReturn(List.of());

        var resultado = service.validar(version.getId());

        assertThat(resultado.valido()).isFalse();
        assertThat(resultado.mensajes()).extracting(ValidacionMensaje::codigo).containsExactly("VERSION_FINALIZADA");
    }

    @Test
    void validarDevuelveLasInconsistenciasDeLaCarrera() {
        when(claseProgramadaRepository.findDistinctByHorarioVersionId(version.getId())).thenReturn(List.of(clase(null)));

        var resultado = service.validar(version.getId());

        assertThat(resultado.valido()).isFalse();
        assertThat(resultado.mensajes()).extracting(ValidacionMensaje::codigo).contains("SIN_DOCENTE");
    }

    @Test
    void elEncabezadoDelExcelDiceLaCarreraDeLaVersion() throws Exception {
        when(claseProgramadaRepository.findDistinctByHorarioVersionId(version.getId())).thenReturn(List.of());

        byte[] archivo = service.generarArchivo(version.getId());

        try (Workbook libro = WorkbookFactory.create(new ByteArrayInputStream(archivo))) {
            assertThat(libro.getSheetAt(0).getRow(1).getCell(0).getStringCellValue())
                    .isEqualTo("CARRERA: Ingeniería en Sistemas");
        }
    }

    private ClaseProgramada clase(org.uam.sistemahorarios.entity.Docente docente) {
        Materia materia = new Materia();
        materia.setId(UUID.randomUUID());
        materia.setNombre("Cálculo");
        materia.setHorasSemanales(2);
        ClaseProgramada clase = new ClaseProgramada();
        clase.setId(UUID.randomUUID());
        clase.setHorarioVersion(version);
        clase.setMateria(materia);
        clase.setDocente(docente);
        clase.setModalidadAsignada(Modalidad.PRESENCIAL);
        clase.getCarreras().add(carrera);
        SesionClase sesion = new SesionClase();
        sesion.setDiaSemana(DiaSemana.LUNES);
        sesion.setHoraInicio(LocalTime.of(8, 0));
        sesion.setHoraFin(LocalTime.of(10, 0));
        clase.agregarSesion(sesion);
        return clase;
    }
}
