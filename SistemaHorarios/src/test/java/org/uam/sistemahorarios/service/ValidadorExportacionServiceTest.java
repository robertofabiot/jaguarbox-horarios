package org.uam.sistemahorarios.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.entity.Grupo;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.Materia;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.DiaSemana;

class ValidadorExportacionServiceTest {

    private final DocentesDelPeriodo docentesDelPeriodo = mock(DocentesDelPeriodo.class);
    private final ValidadorExportacionService validador =
            new ValidadorExportacionService(mock(ValidadorHorarioService.class), docentesDelPeriodo);
    private final HorarioVersion version = new HorarioVersion();

    @BeforeEach
    void setUp() {
        PeriodoAcademico periodo = new PeriodoAcademico();
        periodo.setNombre(PeriodoAcademico.nombrePara(2027, 1));
        version.setPeriodoAcademico(periodo);
        when(docentesDelPeriodo.disponible(any(), any())).thenReturn(true);
    }

    @Test
    void horarioCompletoEsValido() {
        Materia calculo = materia("Cálculo", 4);
        ClaseProgramada clase = clase(calculo, 1, new Docente(), sesion(DiaSemana.LUNES, 8, 10), sesion(DiaSemana.MIERCOLES, 8, 10));

        ValidacionResultado resultado = validador.validar(version, List.of(clase));

        assertThat(resultado.valido()).isTrue();
        assertThat(resultado.mensajes()).isEmpty();
    }

    @Test
    void claseSinDocenteBloqueaLaExportacion() {
        Materia calculo = materia("Cálculo", 2);
        ClaseProgramada clase = clase(calculo, 3, null, sesion(DiaSemana.LUNES, 8, 10));

        ValidacionResultado resultado = validador.validar(version, List.of(clase));

        assertThat(resultado.valido()).isFalse();
        assertThat(resultado.mensajes()).singleElement().satisfies(mensaje -> {
            assertThat(mensaje.codigo()).isEqualTo("SIN_DOCENTE");
            assertThat(mensaje.mensaje()).contains("Cálculo", "grupo 3");
        });
    }

    @Test
    void sumaLasHorasDeTodasLasClasesDelMismoGrupo() {
        Materia calculo = materia("Cálculo", 4);
        ClaseProgramada lunes = clase(calculo, 1, new Docente(), sesion(DiaSemana.LUNES, 8, 10));
        ClaseProgramada miercoles = clase(calculo, 1, new Docente(), sesion(DiaSemana.MIERCOLES, 8, 10));

        ValidacionResultado resultado = validador.validar(version, List.of(lunes, miercoles));

        assertThat(resultado.valido()).isTrue();
    }

    @Test
    void grupoConMenosHorasDeLasRequeridasBloqueaLaExportacion() {
        Materia calculo = materia("Cálculo", 4);
        ClaseProgramada grupo1 = clase(calculo, 1, new Docente(), sesion(DiaSemana.LUNES, 8, 10), sesion(DiaSemana.MIERCOLES, 8, 10));
        ClaseProgramada grupo2 = clase(calculo, 2, new Docente(), sesion(DiaSemana.MARTES, 8, 0, 9, 30));

        ValidacionResultado resultado = validador.validar(version, List.of(grupo1, grupo2));

        assertThat(resultado.valido()).isFalse();
        assertThat(resultado.mensajes()).singleElement().satisfies(mensaje -> {
            assertThat(mensaje.codigo()).isEqualTo("HORAS_FALTANTES");
            assertThat(mensaje.mensaje()).contains("grupo 2", "requeridas: 4", "programadas: 1.5");
        });
    }

    private List<String> codigos(ValidacionResultado resultado) {
        return resultado.mensajes().stream().map(ValidacionMensaje::codigo).toList();
    }

    private Materia materia(String nombre, int horasSemanales) {
        Materia materia = new Materia();
        materia.setId(UUID.randomUUID());
        materia.setNombre(nombre);
        materia.setHorasSemanales(horasSemanales);
        return materia;
    }

    private ClaseProgramada clase(Materia materia, int grupo, Docente docente, SesionClase... sesiones) {
        ClaseProgramada clase = new ClaseProgramada();
        clase.setMateria(materia);
        clase.setGrupo(new Grupo(grupo, null));
        clase.setDocente(docente);
        for (SesionClase sesion : sesiones) {
            clase.agregarSesion(sesion);
        }
        return clase;
    }

    private SesionClase sesion(DiaSemana dia, int horaInicio, int horaFin) {
        return sesion(dia, horaInicio, 0, horaFin, 0);
    }

    private SesionClase sesion(DiaSemana dia, int horaInicio, int minutoInicio, int horaFin, int minutoFin) {
        SesionClase sesion = new SesionClase();
        sesion.setDiaSemana(dia);
        sesion.setHoraInicio(LocalTime.of(horaInicio, minutoInicio));
        sesion.setHoraFin(LocalTime.of(horaFin, minutoFin));
        return sesion;
    }
}
