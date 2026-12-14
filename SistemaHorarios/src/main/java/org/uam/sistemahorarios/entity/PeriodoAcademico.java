package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
// Sin restricción única en la base: un período borrado (borrado lógico) sigue en la tabla y se debe
// poder volver a crear. Los duplicados los impide PeriodoAcademicoService.
@Table(name = "periodos_academicos")
public class PeriodoAcademico extends EntidadBase {

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String nombre;

    @NotNull
    @Min(2000)
    @Max(2100)
    @Column(nullable = false)
    private Integer anio;

    @NotNull
    @Min(1)
    @Max(2)
    @Column(nullable = false)
    private Integer semestre;

    @NotNull
    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @NotNull
    @Column(name = "fecha_fin", nullable = false)
    private LocalDate fechaFin;

    /**
     * Si ya se importó la lista de docentes del período. Mientras no, todos los docentes están
     * disponibles en él.
     */
    @Column(name = "lista_docentes_importada", nullable = false)
    private boolean listaDocentesImportada = false;

    /** El nombre de un período se arma con su año y semestre: "Semestre I - 2027". */
    public static String nombrePara(int anio, int semestre) {
        return "Semestre " + (semestre == 1 ? "I" : "II") + " - " + anio;
    }

    @AssertTrue(message = "La fecha de inicio no puede ser posterior a la de fin.")
    public boolean isRangoFechasValido() {
        return fechaInicio == null || fechaFin == null || !fechaInicio.isAfter(fechaFin);
    }
}
