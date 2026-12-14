package org.uam.sistemahorarios.dto;

import java.util.List;
import java.util.UUID;
import org.uam.sistemahorarios.entity.Salon;

/** El salón que quedó en una sesión y las advertencias que no impidieron asignarlo. */
public record SalonAsignado(UUID sesionId, Salon salon, List<ValidacionMensaje> advertencias) {
}
