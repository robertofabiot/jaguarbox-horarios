package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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
@Table(
        name = "periodos_academicos",
        uniqueConstraints = @UniqueConstraint(columnNames = {"anio", "semestre"})
)
public class PeriodoAcademico extends EntidadBase {

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, unique = true, length = 100)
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

    /** El nombre de un período se arma con su año y semestre: "Semestre I - 2027". */
    public static String nombrePara(int anio, int semestre) {
        return "Semestre " + (semestre == 1 ? "I" : "II") + " - " + anio;
    }

    @AssertTrue(message = "fechaInicio debe ser menor o igual a fechaFin")
    public boolean isRangoFechasValido() {
        return fechaInicio == null || fechaFin == null || !fechaInicio.isAfter(fechaFin);
    }
}
