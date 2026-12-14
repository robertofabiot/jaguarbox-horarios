package org.uam.sistemahorarios.dto;

/** Un error de la lista importada. fila es el número de fila de Excel, empezando en 1. */
public record ErrorDeFila(int fila, String mensaje) {
}
