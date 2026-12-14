package org.uam.sistemahorarios.repository;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.DiaSemana;

public interface SesionClaseRepository extends JpaRepository<SesionClase, UUID> {
    List<SesionClase> findByClaseProgramadaId(UUID claseProgramadaId);
    List<SesionClase> findByDiaSemana(DiaSemana diaSemana);

    /** Las sesiones que usan un salón en un período, día y franja, de cualquier versión. */
    @Query("select s from SesionClase s join s.claseProgramada c join c.horarioVersion v"
            + " where s.salon.id = :salonId and v.periodoAcademico.id = :periodoId"
            + " and s.diaSemana = :dia and s.horaInicio < :fin and s.horaFin > :inicio")
    List<SesionClase> queUsanElSalon(@Param("salonId") UUID salonId, @Param("periodoId") UUID periodoId,
                                     @Param("dia") DiaSemana dia, @Param("inicio") LocalTime inicio,
                                     @Param("fin") LocalTime fin);

    long countBySalonId(UUID salonId);
}
