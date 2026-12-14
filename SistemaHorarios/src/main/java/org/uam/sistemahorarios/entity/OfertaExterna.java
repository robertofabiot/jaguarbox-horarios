package org.uam.sistemahorarios.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Una materia que administra otra facultad (Metodología de la Investigación, Educación Ambiental…) y que
 * los estudiantes de una carrera-semestre llevan en alguno de los grupos que esa facultad abre. El
 * coordinador registra solo los grupos que le encajan, con el número que les dio la otra facultad.
 *
 * <p>Vive por período y carrera-semestre, fuera de las versiones: se ve en todas las del semestre y no se
 * copia al duplicar una. No es una {@code ClaseProgramada} a propósito: su horario lo define la otra
 * facultad, así que no se valida ningún choque (ni con las clases de la carrera, ni entre grupos
 * externos, ni del docente) y no va en el Excel de Sala Docente ni en sus validaciones. La materia, la
 * facultad y el docente son texto libre, sin relación con los catálogos.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "ofertas_externas")
public class OfertaExterna extends EntidadBase {

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "periodo_academico_id", nullable = false)
    private PeriodoAcademico periodoAcademico;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "carrera_id", nullable = false)
    private Carrera carrera;

    @NotBlank
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String materia;

    @Size(max = 20)
    @Column(length = 20)
    private String codigo;

    @NotBlank
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String facultad;

    @OneToMany(mappedBy = "oferta", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderColumn(name = "orden")
    private List<GrupoExterno> grupos = new ArrayList<>();
}
