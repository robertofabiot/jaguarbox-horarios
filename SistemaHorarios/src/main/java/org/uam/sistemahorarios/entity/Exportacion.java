package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.uam.sistemahorarios.enums.EstadoExportacion;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exportaciones")
public class Exportacion extends EntidadBase {

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "horario_version_id", nullable = false)
    private HorarioVersion horarioVersion;

    @NotBlank
    @Size(max = 255)
    @Column(name = "nombre_archivo", nullable = false)
    private String nombreArchivo;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoExportacion estado = EstadoExportacion.PENDIENTE;

    @Size(max = 255)
    @Column(name = "ruta_archivo", length = 255)
    private String rutaArchivo;

    @Column(name = "fecha_generacion")
    private LocalDateTime fechaGeneracion;
}
