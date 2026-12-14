package org.uam.sistemahorarios.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Un grupo que abre la otra facultad, con el número que ella le dio. No es una EntidadBase: sus filas se
 * borran de verdad junto con su oferta.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "grupos_externos")
public class GrupoExterno {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "oferta_externa_id", nullable = false)
    private OfertaExterna oferta;

    @NotNull
    @Min(1)
    @Column(name = "numero_grupo", nullable = false)
    private Integer numeroGrupo;

    @Size(max = 150)
    @Column(length = 150)
    private String docente;

    // Con @OrderColumn a propósito: dos colecciones EAGER anidadas sin él dan MultipleBagFetchException.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "grupos_externos_sesiones", joinColumns = @JoinColumn(name = "grupo_externo_id"))
    @OrderColumn(name = "orden")
    private List<SesionExterna> sesiones = new ArrayList<>();
}
