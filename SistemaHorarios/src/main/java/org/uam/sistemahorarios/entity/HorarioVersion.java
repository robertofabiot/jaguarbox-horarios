package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.EstadoVersion;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "horario_versiones",
        uniqueConstraints = @UniqueConstraint(columnNames = {"periodo_academico_id", "carrera_id", "numero_version"})
)
public class HorarioVersion extends EntidadBase {

    /** Quien creó la versión. No cambia al editarla. */
    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    /** Quien la modificó por última vez (al crearla, el mismo creador). */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "modificado_por_id")
    private Usuario modificadoPor;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "periodo_academico_id", nullable = false)
    private PeriodoAcademico periodoAcademico;

    /** Carrera-semestre dueña de la versión. Cada una numera sus versiones por su cuenta. */
    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "carrera_id", nullable = false)
    private Carrera carrera;

    @NotNull
    @Min(1)
    @Column(name = "numero_version", nullable = false)
    private Integer numeroVersion;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoVersion estado = EstadoVersion.BORRADOR;

    @Size(max = 255)
    @Column(length = 255)
    private String observaciones;

    public HorarioVersion crearNuevaVersion() {
        HorarioVersion nuevaVersion = new HorarioVersion();
        nuevaVersion.setUsuario(usuario);
        nuevaVersion.setPeriodoAcademico(periodoAcademico);
        nuevaVersion.setCarrera(carrera);
        nuevaVersion.setNumeroVersion(numeroVersion + 1);
        nuevaVersion.setEstado(EstadoVersion.BORRADOR);
        nuevaVersion.setObservaciones("Duplicada desde version " + numeroVersion);
        return nuevaVersion;
    }

    /** Si sus clases se pueden cambiar. Solo un borrador se edita. */
    public boolean isEditable() {
        return estado != null && estado.esEditable();
    }

    /** Estados a los que el coordinador puede pasarla, para que el frontend no repita las reglas. */
    public List<EstadoVersion> getEstadosSiguientes() {
        return estado == null ? List.of() : estado.siguientes();
    }
}
