package org.uam.sistemahorarios.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.validation.constraints.NotEmpty;
import jakarta.persistence.JoinTable;
import java.util.Set;
import java.util.HashSet;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.EstadoClase;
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

    @ManyToOne(fetch = FetchType.EAGER, optional = true)
    @JoinColumn(name = "docente_id", nullable = true)
    private Docente docente;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "materia_id", nullable = false)
    private Materia materia;

    @NotEmpty
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "clases_programadas_carreras",
        joinColumns = @JoinColumn(name = "clase_programada_id"),
        inverseJoinColumns = @JoinColumn(name = "carrera_id")
    )
    private Set<Carrera> carreras = new HashSet<>();

    @NotNull
    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private Grupo grupo;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "modalidad_asignada", nullable = false, length = 20)
    private Modalidad modalidadAsignada;

    @Size(max = 255)
    @Column(length = 255)
    private String observaciones;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoClase estado = EstadoClase.REGISTRADO;

    @OneToMany(mappedBy = "claseProgramada", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("diaSemana ASC, horaInicio ASC")
    private Set<SesionClase> sesiones = new java.util.LinkedHashSet<>();

    private String ambiente = "";

    /**
     * Coordinador que creó la clase. Es informativo: la editan todos los coordinadores de su
     * carrera dueña. Es nulo en las clases creadas sin sesión (seguridad apagada).
     */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "creado_por_id")
    private Usuario creadoPor;

    /**
     * Por qué la clase se asigna en un horario que el docente tiene bloqueado (por ejemplo, el
     * docente lo aceptó). Solo tiene valor mientras alguna sesión choca con un bloqueo.
     */
    @Size(max = 255)
    @Column(name = "justificacion_bloqueo", length = 255)
    private String justificacionBloqueo;

    /**
     * Último que creó o cambió la clase, y cuándo. Solo se guarda el último cambio: las versiones
     * del horario ya sirven de historial. No cuenta los cambios de estado de la exportación ni de
     * la revisión de la sala docente. Nulo sin sesión (seguridad apagada).
     */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "modificado_por_id")
    private Usuario modificadoPor;

    @Column(name = "fecha_modificacion")
    private LocalDateTime fechaModificacion;

    /** Registra quién hizo el último cambio de contenido de la clase. */
    public void registrarEdicion(Usuario autor) {
        modificadoPor = autor;
        fechaModificacion = LocalDateTime.now();
    }

    public int calcularHorasAsignadas() {
        int minutos = sesiones.stream()
                .mapToInt(SesionClase::calcularDuracionMinutos)
                .sum();
        return minutos / 60;
    }

    public void reemplazarSesiones(java.util.Collection<SesionClase> nuevasSesiones) {
        sesiones.clear();
        nuevasSesiones.forEach(this::agregarSesion);
    }

    public void agregarSesion(SesionClase sesion) {
        sesion.setClaseProgramada(this);
        sesiones.add(sesion);
    }

    /** El número del grupo, tal como lo traía la clase antes de que el grupo fuera una entidad. */
    public Integer getNumeroGrupo() {
        return grupo == null ? null : grupo.getNumero();
    }
}
