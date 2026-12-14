package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "carreras",
        // Cada fila es un semestre de la carrera: el nombre y el código se repiten entre semestres.
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"codigo", "semestre"}),
                @UniqueConstraint(columnNames = {"nombre", "semestre"})
        }
)
public class Carrera extends EntidadBase {

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String nombre;

    @Size(max = 255)
    @Column(length = 255)
    private String descripcion;

    @NotBlank
    @Size(max = 20)
    @Column(nullable = false, length = 20)
    private String codigo;

    @Column(nullable = false)
    private Integer semestre;

    /** Facultad a la que pertenece la carrera. Opcional mientras el frontend no la envíe. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "facultad_id")
    private Facultad facultad;

    /** Para los mensajes: "Ingeniería en Sistemas (semestre 1)". No es un getter para no salir en el JSON. */
    public String descripcionCorta() {
        return nombre + " (semestre " + semestre + ")";
    }
}
