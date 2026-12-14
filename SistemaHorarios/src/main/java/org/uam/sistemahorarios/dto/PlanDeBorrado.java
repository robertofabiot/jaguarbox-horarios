package org.uam.sistemahorarios.dto;

import java.util.List;

/**
 * Lo que borrar una materia o una carrera-semestre se llevaría, y lo que lo impide. Si hay
 * impedimentos, el borrado no se hace.
 *
 * @param seBorran clases que se borran
 * @param seQuitan clases compartidas a las que solo se les quita la carrera (vacía para una materia)
 * @param materiasExternas materias externas que se borran (vacía para una materia)
 * @param impedimentos un mensaje por cada cosa que impide el borrado
 */
public record PlanDeBorrado(
        List<String> seBorran,
        List<String> seQuitan,
        List<String> materiasExternas,
        List<ValidacionMensaje> impedimentos
) {
}
