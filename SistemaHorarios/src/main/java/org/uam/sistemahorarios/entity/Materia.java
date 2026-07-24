package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.Modalidad;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "materias")
public class Materia extends EntidadBase {

    @NotBlank
    @Size(max = 20)
    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @NotBlank
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String nombre;

    @NotNull
    @Min(1)
    @Column(name = "horas_semanales", nullable = false)
    private Integer horasSemanales;

    @NotNull
    @Min(1)
    @Column(name = "horas_totales", nullable = false)
    private Integer horasTotales;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "modalidad_tentativa", nullable = false, length = 20)
    private Modalidad modalidadTentativa;

    @NotNull
    @Column(name = "es_intocable", nullable = false)
    private Boolean esIntocable = false;

    @NotNull
    @Min(1)
    @Column(name = "nivel_academico", nullable = false)
    private Integer nivelAcademico;
}
