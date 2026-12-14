package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * El grupo de una clase: su número y, si se sabe, cuántos estudiantes tiene. Es de la clase y no
 * de una carrera: "Cálculo grupo 1" es un solo grupo aunque lo vean varias carreras. Vive con su
 * clase: se crea, cambia, copia al duplicar una versión y se borra con ella.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "grupos")
public class Grupo extends EntidadBase {

    @NotNull
    @Min(1)
    @Column(nullable = false)
    private Integer numero;

    @Min(0)
    @Column(name = "cantidad_estudiantes")
    private Integer cantidadEstudiantes;

    public Grupo(Integer numero, Integer cantidadEstudiantes) {
        this.numero = numero;
        this.cantidadEstudiantes = cantidadEstudiantes;
    }
}
