package org.uam.sistemahorarios.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.LocalTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.DiaSemana;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sesiones_clase")
public class SesionClase extends EntidadBase {

    @JsonIgnore
    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "clase_programada_id", nullable = false)
    private ClaseProgramada claseProgramada;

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

    /** El salón asignado a esta sesión; opcional. La sesión es la asignación. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "salon_id")
    private Salon salon;

    /**
     * Al editar una clase, la sesión vieja que esta reemplaza (null si es nueva). No se guarda: solo
     * sirve para que la sesión conserve su salón.
     */
    @JsonIgnore
    @Transient
    private UUID reemplazaA;

    public int calcularDuracionMinutos() {
        if (horaInicio == null || horaFin == null) {
            return 0;
        }
        return (int) Duration.between(horaInicio, horaFin).toMinutes();
    }

    public boolean seSolapaCon(SesionClase otra) {
        if (otra == null || diaSemana == null || horaInicio == null || horaFin == null) {
            return false;
        }
        return diaSemana == otra.diaSemana
                && horaInicio.isBefore(otra.horaFin)
                && horaFin.isAfter(otra.horaInicio);
    }

    @AssertTrue(message = "La hora de inicio debe ser anterior a la hora de fin.")
    public boolean isRangoHorasValido() {
        return horaInicio == null || horaFin == null || horaInicio.isBefore(horaFin);
    }
}
