package org.uam.sistemahorarios.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.uam.sistemahorarios.enums.Rol;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "usuarios")
public class Usuario extends EntidadBase {

    @NotBlank
    @Size(max = 100)
    @Column(name = "nombre_completo", nullable = false, length = 100)
    private String nombreCompleto;

    @Email
    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, unique = true, length = 100)
    private String correo;

    @NotBlank
    @Size(max = 255)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol = Rol.COORDINADOR;

    /** Facultad del decano. En el coordinador es la de su carrera. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "facultad_id")
    private Facultad facultad;

    /** Código de la carrera del coordinador: abarca todos sus semestres. */
    @Size(max = 20)
    @Column(name = "codigo_carrera", length = 20)
    private String codigoCarrera;

    /**
     * Si la cuenta puede iniciar sesión. Las cuentas no se borran: quedan en el historial de las
     * versiones y las clases, así que se desactivan. No se llama {@code activo} porque esa columna
     * ya la usa el borrado lógico.
     */
    @Column(nullable = false)
    private boolean habilitada = true;
}
