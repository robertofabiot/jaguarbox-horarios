package org.uam.sistemahorarios.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "configuracion")
public class Configuracion {

    @Id
    private Long id = 1L;

    private int diasAlertaEnviado = 3;

    /** Período con el que se abre el horario. Lo elige el administrador. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "periodo_activo_id")
    private PeriodoAcademico periodoActivo;
}
