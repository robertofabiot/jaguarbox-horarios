package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.EstadoCivil;
import org.uam.sistemahorarios.enums.GradoAcademico;
import org.uam.sistemahorarios.enums.Sexo;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "docentes")
public class Docente extends EntidadBase {

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String nombres;

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String apellidos;

    @Email
    @NotBlank
    @Size(max = 100)
    @Column(name = "correo_institucional", nullable = false, unique = true, length = 100)
    private String correoInstitucional;

    @Size(max = 20)
    @Column(length = 20, unique = true)
    private String cedula;

    @Size(max = 20)
    @Column(length = 20)
    private String telefono;

    @Min(0)
    @Column(name = "exp_docente")
    private Integer expDocente = 0;

    @Min(0)
    @Column(name = "exp_laboral")
    private Integer expLaboral = 0;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "ultimo_grado_acad", nullable = false, length = 50)
    private GradoAcademico ultimoGradoAcad;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_civil", nullable = false, length = 20)
    private EstadoCivil estadoCivil;

    @Size(max = 255)
    @Column(length = 255)
    private String domicilio;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Sexo sexo;

    /** Color con el que se ve en el horario, #RRGGBB. Sin color, el frontend usa uno calculado. */
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "El color debe tener el formato #RRGGBB.")
    @Column(length = 7)
    private String color;

    /** Sin espacios y en mayúsculas. Una cédula vacía es lo mismo que no tenerla. */
    public static String normalizarCedula(String cedula) {
        if (cedula == null || cedula.isBlank()) {
            return null;
        }
        return cedula.replaceAll("\\s+", "").toUpperCase();
    }

    public String getEstadoCivilParaExcel() {
        return estadoCivil == null ? "" : estadoCivil.name();
    }
}
