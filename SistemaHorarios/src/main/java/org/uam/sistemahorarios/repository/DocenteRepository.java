package org.uam.sistemahorarios.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.uam.sistemahorarios.entity.Docente;

public interface DocenteRepository extends JpaRepository<Docente, UUID> {
    List<Docente> findAllByOrderByApellidosAscNombresAsc();
    Optional<Docente> findByCorreoInstitucionalIgnoreCase(String correoInstitucional);
    Optional<Docente> findByCedula(String cedula);

    /** Las consultas derivadas no ven a los docentes borrados, pero su correo sigue ocupado. */
    @Query(value = "select count(*) > 0 from docentes where lower(correo_institucional) = lower(:correo) and activo = false",
            nativeQuery = true)
    boolean existeBorradoConCorreo(@Param("correo") String correo);
}
