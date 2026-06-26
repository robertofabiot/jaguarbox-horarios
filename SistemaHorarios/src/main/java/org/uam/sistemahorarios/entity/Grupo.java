package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.Turno;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "grupos")
public class Grupo extends EntidadBase {

    @NotNull
    @Min(1)
    @Column(nullable = false)
    private Integer codigo;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "carrera_id", nullable = false)
    private Carrera carrera;

    @NotNull
    @Min(1)
    @Column(name = "nivel_academico", nullable = false)
    private Integer nivelAcademico;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "turno_preferido", nullable = false, length = 20)
    private Turno turnoPreferido;

    @Min(0)
    @Column(name = "cantidad_estudiantes")
    private Integer cantidadEstudiantes = 0;

    @NotNull
    @Column(nullable = false)
    private Boolean activo = true;
}
