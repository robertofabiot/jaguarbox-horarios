package org.uam.sistemahorarios.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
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
    
    private String periodoAcademico = "II SEM 2026";
    private String fechaInicio = "09/03/2026";
    private String fechaFin = "12/07/2026";
}
