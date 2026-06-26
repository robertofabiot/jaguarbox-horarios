package org.uam.sistemahorarios.service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.ExportacionRequest;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Exportacion;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.EstadoExportacion;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.ExportacionRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;

@Service
@RequiredArgsConstructor
public class ExportacionService {
    private final ExportacionRepository exportacionRepository;
    private final HorarioVersionRepository horarioVersionRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final ReferenciaService referenciaService;

    public List<Exportacion> listar(UUID horarioVersionId) {
        if (horarioVersionId == null) {
            return exportacionRepository.findAll();
        }
        return exportacionRepository.findByHorarioVersionIdOrderByFechaCreacionDesc(horarioVersionId);
    }

    public Exportacion obtener(UUID id) {
        return exportacionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Exportacion no encontrada: " + id));
    }

    @Transactional
    public Exportacion registrar(ExportacionRequest request) {
        HorarioVersion version = referenciaService.obtener(horarioVersionRepository, request.horarioVersionId(), "HorarioVersion");
        Exportacion exportacion = new Exportacion();
        exportacion.setHorarioVersion(version);
        exportacion.setNombreArchivo(nombreArchivo(request.nombreArchivo()));
        exportacion.setEstado(EstadoExportacion.GENERADA);
        exportacion.setFechaGeneracion(LocalDateTime.now());
        exportacion.setRutaArchivo("/api/exportaciones/" + version.getId() + "/archivo");
        return exportacionRepository.save(exportacion);
    }

    @Transactional(readOnly = true)
    public byte[] generarArchivo(UUID horarioVersionId) {
        HorarioVersion version = referenciaService.obtener(horarioVersionRepository, horarioVersionId.toString(), "HorarioVersion");
        List<ClaseProgramada> clases = claseProgramadaRepository.findByHorarioVersionId(version.getId());
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Horario");
            Row header = sheet.createRow(0);
            String[] columnas = {"Periodo", "Version", "Grupo", "Carrera", "Materia", "Codigo", "Docente", "Modalidad", "Dia", "Inicio", "Fin"};
            for (int i = 0; i < columnas.length; i++) {
                header.createCell(i).setCellValue(columnas[i]);
            }
            int rowIndex = 1;
            for (ClaseProgramada clase : clases) {
                for (SesionClase sesion : clase.getSesiones()) {
                    Row row = sheet.createRow(rowIndex++);
                    row.createCell(0).setCellValue(version.getPeriodoAcademico().getNombre());
                    row.createCell(1).setCellValue(version.getNumeroVersion());
                    row.createCell(2).setCellValue(String.valueOf(clase.getGrupo().getCodigo()));
                    row.createCell(3).setCellValue(clase.getGrupo().getCarrera().getNombre());
                    row.createCell(4).setCellValue(clase.getMateria().getNombre());
                    row.createCell(5).setCellValue(clase.getMateria().getCodigo());
                    row.createCell(6).setCellValue(clase.getDocente().getNombres() + " " + clase.getDocente().getApellidos());
                    row.createCell(7).setCellValue(clase.getModalidadAsignada().name());
                    row.createCell(8).setCellValue(sesion.getDiaSemana().name());
                    row.createCell(9).setCellValue(sesion.getHoraInicio().toString());
                    row.createCell(10).setCellValue(sesion.getHoraFin().toString());
                }
            }
            for (int i = 0; i < columnas.length; i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.write(output);
            return output.toByteArray();
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo generar el archivo de horario.", exception);
        }
    }

    private String nombreArchivo(String solicitado) {
        if (solicitado == null || solicitado.isBlank()) {
            return "documentoParaSalaDocente.xlsx";
        }
        return solicitado.endsWith(".xlsx") ? solicitado : solicitado + ".xlsx";
    }
}
