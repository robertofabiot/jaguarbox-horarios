package org.uam.sistemahorarios.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.Modalidad;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "clases_programadas")
public class ClaseProgramada extends EntidadBase {

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "horario_version_id", nullable = false)
    private HorarioVersion horarioVersion;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "docente_id", nullable = false)
    private Docente docente;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "materia_id", nullable = false)
    private Materia materia;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private Grupo grupo;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "modalidad_asignada", nullable = false, length = 20)
    private Modalidad modalidadAsignada;

    @NotNull
    @Column(nullable = false)
    private Boolean bloqueada = false;

    @Size(max = 255)
    @Column(length = 255)
    private String observaciones;

    @OneToMany(mappedBy = "claseProgramada", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("diaSemana ASC, horaInicio ASC")
    private List<SesionClase> sesiones = new ArrayList<>();

    public int calcularHorasAsignadas() {
        int minutos = sesiones.stream()
                .mapToInt(SesionClase::calcularDuracionMinutos)
                .sum();
        return minutos / 60;
    }

    public void reemplazarSesiones(List<SesionClase> nuevasSesiones) {
        sesiones.clear();
        nuevasSesiones.forEach(this::agregarSesion);
    }

    public void agregarSesion(SesionClase sesion) {
        sesion.setClaseProgramada(this);
        sesiones.add(sesion);
    }
}
