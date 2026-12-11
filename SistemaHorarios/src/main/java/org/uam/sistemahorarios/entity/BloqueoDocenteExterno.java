package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.DiaSemana;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "bloqueos_docente_externo")
public class BloqueoDocenteExterno extends EntidadBase {

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "docente_id", nullable = false)
    private Docente docente;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana", nullable = false, length = 15)
    private DiaSemana diaSemana;

    @NotNull
    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @NotNull
    @Column(name = "hora_fin", nullable = false)
    private LocalTime horaFin;

    @Size(max = 100)
    @Column(name = "carrera_origen", length = 100)
    private String carreraOrigen;

    @Size(max = 255)
    @Column(length = 255)
    private String observacion;

    @AssertTrue(message = "La hora de inicio debe ser anterior a la hora de fin.")
    public boolean isRangoHorasValido() {
        return horaInicio == null || horaFin == null || horaInicio.isBefore(horaFin);
    }
}
