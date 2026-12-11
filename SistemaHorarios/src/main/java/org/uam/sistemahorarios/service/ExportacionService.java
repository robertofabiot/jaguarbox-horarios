package org.uam.sistemahorarios.service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.uam.sistemahorarios.dto.ExportacionRequest;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.dto.ValidacionResultado;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Exportacion;
import org.uam.sistemahorarios.entity.HorarioVersion;
import org.uam.sistemahorarios.entity.SesionClase;
import org.uam.sistemahorarios.enums.EstadoClase;
import org.uam.sistemahorarios.enums.EstadoExportacion;
import org.uam.sistemahorarios.enums.EstadoVersion;
import org.uam.sistemahorarios.exception.RecursoNoEncontradoException;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.CarreraRepository;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.ExportacionRepository;
import org.uam.sistemahorarios.repository.HorarioVersionRepository;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class ExportacionService {
    private final ExportacionRepository exportacionRepository;
    private final HorarioVersionRepository horarioVersionRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final ReferenciaService referenciaService;
    private final ValidadorExportacionService validadorExportacionService;
    private final CarreraRepository carreraRepository;
    private final AccesoService accesoService;
    private final HorarioVersionService horarioVersionService;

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

    public ValidacionResultado validar(UUID horarioVersionId, UUID carreraId) {
        carreraRepository.findById(carreraId).ifPresent(accesoService::exigirVer);
        HorarioVersion version = version(horarioVersionId);
        return validarExportacion(version, clasesDeCarrera(version, carreraId));
    }

    /**
     * Genera el Excel de una carrera. Solo se exporta una versión cerrada: la primera descarga de
     * una versión en revisión la deja exportada y marca sus clases como enviadas.
     */
    @Transactional
    public byte[] generarArchivo(UUID horarioVersionId, UUID carreraId) {
        carreraRepository.findById(carreraId).ifPresent(accesoService::exigirEditar);
        HorarioVersion version = version(horarioVersionId);
        List<ClaseProgramada> clases = clasesDeCarrera(version, carreraId);
        ValidacionResultado validacion = validarExportacion(version, clases);
        if (!validacion.valido()) {
            throw new ReglaHorarioException(validacion.mensajes());
        }

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sala Docente");
            org.uam.sistemahorarios.entity.PeriodoAcademico periodo = version.getPeriodoAcademico();
            DateTimeFormatter formatoFecha = DateTimeFormatter.ofPattern("dd/MM/yyyy");

            // 1. FUENTES
            org.apache.poi.ss.usermodel.Font fontTitle = workbook.createFont();
            fontTitle.setBold(true);
            fontTitle.setFontHeightInPoints((short) 24);

            org.apache.poi.ss.usermodel.Font fontSubTitle = workbook.createFont();
            fontSubTitle.setBold(true);
            fontSubTitle.setFontHeightInPoints((short) 12);

            org.apache.poi.ss.usermodel.Font fontHeader = workbook.createFont();
            fontHeader.setBold(true);
            fontHeader.setColor(org.apache.poi.ss.usermodel.IndexedColors.WHITE.getIndex());

            // 2. ESTILOS DE CELDA
            // Estilo para Fila 1 (Título Principal)
            org.apache.poi.ss.usermodel.CellStyle styleTitle = workbook.createCellStyle();
            styleTitle.setFont(fontTitle);
            styleTitle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            styleTitle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            styleTitle.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.THICK);
            styleTitle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THICK);
            styleTitle.setBorderLeft(org.apache.poi.ss.usermodel.BorderStyle.THICK);
            styleTitle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THICK);

            // Estilo para Fila 2 (Subtítulos)
            org.apache.poi.ss.usermodel.CellStyle styleSubTitle = workbook.createCellStyle();
            styleSubTitle.setFont(fontSubTitle);
            styleSubTitle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            styleSubTitle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            styleSubTitle.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.THICK);
            styleSubTitle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THICK);
            styleSubTitle.setBorderLeft(org.apache.poi.ss.usermodel.BorderStyle.THICK);
            styleSubTitle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THICK);

            // Estilo para Encabezados (Fila 3) con color #4FBDC6 y bordes
            org.apache.poi.xssf.usermodel.XSSFCellStyle styleHeader = (org.apache.poi.xssf.usermodel.XSSFCellStyle) workbook.createCellStyle();
            styleHeader.setFont(fontHeader);
            styleHeader.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            styleHeader.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            styleHeader.setWrapText(true);
            styleHeader.setFillForegroundColor(new org.apache.poi.xssf.usermodel.XSSFColor(new java.awt.Color(79, 189, 198), new org.apache.poi.xssf.usermodel.DefaultIndexedColorMap()));
            styleHeader.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);
            styleHeader.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            styleHeader.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            styleHeader.setBorderLeft(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            styleHeader.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            
            // Estilo para Datos Generales (con bordes finos)
            org.apache.poi.ss.usermodel.CellStyle styleData = workbook.createCellStyle();
            styleData.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            styleData.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            styleData.setBorderLeft(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            styleData.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            styleData.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            styleData.setLocked(false);

            // Estilo para Horarios (Wrap text + bordes)
            org.apache.poi.ss.usermodel.CellStyle wrapStyle = workbook.createCellStyle();
            wrapStyle.setWrapText(true);
            wrapStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            wrapStyle.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            wrapStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            wrapStyle.setBorderLeft(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            wrapStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            wrapStyle.setLocked(false);

            // Estilo oculto y bloqueado para el ID
            org.apache.poi.ss.usermodel.CellStyle styleLocked = workbook.createCellStyle();
            styleLocked.setLocked(true);

            // 3. CONSTRUCCIÓN DE FILAS
            // Fila 0 (A1:S1)
            Row row0 = sheet.createRow(0);
            row0.setHeightInPoints(40f); // Altura cómoda para el título grande
            org.apache.poi.ss.usermodel.Cell cellTitle = row0.createCell(0);
            cellTitle.setCellValue("FACULTAD DE: INGENIERÍA & ARQUITECTURA");
            cellTitle.setCellStyle(styleTitle);
            for (int i = 1; i <= 18; i++) {
                org.apache.poi.ss.usermodel.Cell c = row0.createCell(i);
                c.setCellStyle(styleTitle);
            }
            sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 18)); // A1:S1

            // Fila 1 (A2:S2)
            Row row1 = sheet.createRow(1);
            row1.setHeightInPoints(25f);
            for (int i = 0; i <= 18; i++) {
                row1.createCell(i).setCellStyle(styleSubTitle);
            }
            
            String carreraNombre = "Múltiples";
            if (!clases.isEmpty()) {
                carreraNombre = clases.get(0).getCarreras().stream()
                        .filter(c -> c.getId().equals(carreraId))
                        .findFirst()
                        .map(org.uam.sistemahorarios.entity.Carrera::getNombre)
                        .orElse("Múltiples");
            }
            row1.getCell(0).setCellValue("CARRERA: " + carreraNombre);
            sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(1, 1, 0, 5));
            
            row1.getCell(6).setCellValue("PERÍODO: " + periodo.getNombre());
            sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(1, 1, 6, 9));
            
            row1.getCell(10).setCellValue("FECHA DE INICIO: " + periodo.getFechaInicio().format(formatoFecha));
            sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(1, 1, 10, 13));
            
            row1.getCell(14).setCellValue("FECHA DE FINALIZACION: " + periodo.getFechaFin().format(formatoFecha));
            sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(1, 1, 14, 18));

            // Fila 2 (A3:U3) - Encabezados
            Row headerRow = sheet.createRow(2);
            headerRow.setHeightInPoints(80.64f); // 1.12" * 72 points/inch
            
            String[] columnas = {
                "No", "C", "Nombre del Docente", "Estado civil", "Domicilio", "No. Cédula", 
                "Código Asignatura", "Asignaturas a Impartir", "N° de grupo", "Total Horas clase", 
                "Valor hora clase", "Modalidad", "Horario de Clases de la asignatura", "Aula Asignada", 
                "Exp. Docente (años)", "Exp. Laboral (años)", "Último grado académico", 
                "Teléfono Celular", "E-mail", "Observación", "Estado de Revisión", "ID de Clase"
            };
            
            for (int i = 0; i < columnas.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(columnas[i]);
                cell.setCellStyle(styleHeader);
            }

            // Datos
            int rowIndex = 3;
            int contador = 1;
            for (ClaseProgramada clase : clases) {
                Row row = sheet.createRow(rowIndex++);
                
                org.apache.poi.ss.usermodel.Cell[] cells = new org.apache.poi.ss.usermodel.Cell[22];
                for (int i = 0; i < 22; i++) {
                    cells[i] = row.createCell(i);
                    if (i == 21) {
                        cells[i].setCellStyle(styleLocked);
                    } else {
                        cells[i].setCellStyle(styleData);
                    }
                }
                
                cells[0].setCellValue(contador++);
                cells[1].setCellValue("S"); // Valor por defecto
                
                String nombreCompleto = clase.getDocente() != null ? clase.getDocente().getNombres() + " " + clase.getDocente().getApellidos() : "POR ASIGNAR";
                cells[2].setCellValue(nombreCompleto);
                
                cells[3].setCellValue(clase.getDocente() != null ? clase.getDocente().getEstadoCivilParaExcel() : "");
                cells[4].setCellValue(clase.getDocente() != null ? clase.getDocente().getDomicilio() : "");
                cells[5].setCellValue("N/A"); // Cédula pendiente en DB
                
                cells[6].setCellValue(clase.getMateria().getCodigo());
                cells[7].setCellValue(clase.getMateria().getNombre());
                cells[8].setCellValue(clase.getNumeroGrupo());
                
                cells[9].setCellValue(clase.getMateria().getHorasTotales());
                cells[10].setCellValue(0); // Valor hora pendiente
                
                cells[11].setCellValue(clase.getModalidadAsignada().name());
                
                StringBuilder horarioStr = new StringBuilder();
                for (SesionClase sesion : clase.getSesiones()) {
                    if (horarioStr.length() > 0) horarioStr.append("\n");
                    String inicioStr = sesion.getHoraInicio().toString();
                    if (inicioStr.length() > 5) inicioStr = inicioStr.substring(0, 5);
                    String finStr = sesion.getHoraFin().toString();
                    if (finStr.length() > 5) finStr = finStr.substring(0, 5);
                    horarioStr.append(sesion.getDiaSemana().name()).append(" ").append(inicioStr).append(" - ").append(finStr);
                }
                cells[12].setCellValue(horarioStr.toString());
                cells[12].setCellStyle(wrapStyle);
                
                cells[13].setCellValue(clase.getAmbiente() != null ? clase.getAmbiente() : "");
                
                cells[14].setCellValue(clase.getDocente() != null && clase.getDocente().getExpDocente() != null ? clase.getDocente().getExpDocente() : 0);
                cells[15].setCellValue(clase.getDocente() != null && clase.getDocente().getExpLaboral() != null ? clase.getDocente().getExpLaboral() : 0);
                cells[16].setCellValue(clase.getDocente() != null && clase.getDocente().getUltimoGradoAcad() != null ? clase.getDocente().getUltimoGradoAcad().name() : "");
                cells[17].setCellValue(clase.getDocente() != null ? clase.getDocente().getTelefono() : "");
                cells[18].setCellValue(clase.getDocente() != null ? clase.getDocente().getCorreoInstitucional() : "");
                
                cells[19].setCellValue(clase.getObservaciones());
                cells[20].setCellValue(clase.getEstado().name()); // Estado Real
                
                // ID Oculto para la importación
                cells[21].setCellValue(clase.getId().toString());
            }
            
            // Auto-size columns y agregar espacio extra
            for (int i = 0; i < columnas.length - 2; i++) {
                if (i != 12) {
                    sheet.autoSizeColumn(i);
                    // Agregar padding extra al ancho (unidad es 1/256 de un caracter, agregamos ~4 caracteres extras)
                    sheet.setColumnWidth(i, sheet.getColumnWidth(i) + (4 * 256));
                } else {
                    sheet.setColumnWidth(12, 35 * 256); // Ancho fijo para el horario
                }
            }
            sheet.setColumnHidden(21, true); // Ocultar ID

            // 4. DATA VALIDATION (Lista desplegable para Estado de Revisión)
            org.apache.poi.ss.usermodel.DataValidationHelper validationHelper = sheet.getDataValidationHelper();
            org.apache.poi.ss.util.CellRangeAddressList addressList = new org.apache.poi.ss.util.CellRangeAddressList(3, 1000, 20, 20);
            org.apache.poi.ss.usermodel.DataValidationConstraint constraint = validationHelper.createExplicitListConstraint(new String[]{"PENDIENTE", "APROBADO", "RECHAZADO"});
            org.apache.poi.ss.usermodel.DataValidation dataValidation = validationHelper.createValidation(constraint, addressList);
            dataValidation.setShowErrorBox(true);
            sheet.addValidationData(dataValidation);

            // 5. CONDITIONAL FORMATTING (Colores de fila según Estado)
            org.apache.poi.ss.usermodel.SheetConditionalFormatting sheetCF = sheet.getSheetConditionalFormatting();
            org.apache.poi.ss.util.CellRangeAddress[] regions = { org.apache.poi.ss.util.CellRangeAddress.valueOf("A4:V1001") }; // Aplica a toda la fila (A hasta V)

            // Regla Verde para APROBADO
            org.apache.poi.ss.usermodel.ConditionalFormattingRule ruleAprobado = sheetCF.createConditionalFormattingRule("=$U4=\"APROBADO\"");
            org.apache.poi.ss.usermodel.PatternFormatting fillAprobado = ruleAprobado.createPatternFormatting();
            fillAprobado.setFillBackgroundColor(org.apache.poi.ss.usermodel.IndexedColors.LIGHT_GREEN.index);
            fillAprobado.setFillPattern(org.apache.poi.ss.usermodel.PatternFormatting.SOLID_FOREGROUND);

            // Regla Roja para RECHAZADO
            org.apache.poi.ss.usermodel.ConditionalFormattingRule ruleRechazado = sheetCF.createConditionalFormattingRule("=$U4=\"RECHAZADO\"");
            org.apache.poi.ss.usermodel.PatternFormatting fillRechazado = ruleRechazado.createPatternFormatting();
            fillRechazado.setFillBackgroundColor(org.apache.poi.ss.usermodel.IndexedColors.ROSE.index);
            fillRechazado.setFillPattern(org.apache.poi.ss.usermodel.PatternFormatting.SOLID_FOREGROUND);

            sheetCF.addConditionalFormatting(regions, ruleAprobado, ruleRechazado);

            // Al exportar la versión por primera vez se envía todo lo que no está aprobado. Si ya
            // estaba exportada (otra carrera la exportó antes, o se vuelve a descargar), solo se
            // marcan las clases que nunca se enviaron: las rechazadas conservan la respuesta.
            boolean primeraExportacion = version.getEstado() == EstadoVersion.EN_REVISION;
            for (ClaseProgramada clase : clases) {
                boolean enviar = primeraExportacion
                        ? clase.getEstado() != EstadoClase.APROBADO
                        : clase.getEstado() == EstadoClase.REGISTRADO || clase.getEstado() == EstadoClase.MODIFICADO;
                if (enviar) {
                    clase.setEstado(EstadoClase.ENVIADO);
                }
            }
            claseProgramadaRepository.saveAll(clases);
            horarioVersionService.marcarExportada(version);

            // Proteger hoja
            sheet.protectSheet("horarios-secret");
            if (sheet instanceof org.apache.poi.xssf.usermodel.XSSFSheet) {
                org.apache.poi.xssf.usermodel.XSSFSheet xssfSheet = (org.apache.poi.xssf.usermodel.XSSFSheet) sheet;
                xssfSheet.lockFormatColumns(false);
                xssfSheet.lockFormatRows(false);
                xssfSheet.lockAutoFilter(false);
                xssfSheet.lockSort(false);
            }

            workbook.write(output);
            return output.toByteArray();
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo generar el archivo de horario.", exception);
        }
    }

    private HorarioVersion version(UUID horarioVersionId) {
        return referenciaService.obtener(horarioVersionRepository, horarioVersionId.toString(), "HorarioVersion");
    }

    private ValidacionResultado validarExportacion(HorarioVersion version, List<ClaseProgramada> clases) {
        ValidacionResultado contenido = validadorExportacionService.validar(clases);
        List<ValidacionMensaje> bloqueos = bloqueosDeEstado(version);
        if (bloqueos.isEmpty()) {
            return contenido;
        }
        List<ValidacionMensaje> mensajes = new ArrayList<>(bloqueos);
        mensajes.addAll(contenido.mensajes());
        return new ValidacionResultado(false, mensajes);
    }

    /** Se exporta una versión en revisión, o una exportada para volver a descargarla. */
    private static List<ValidacionMensaje> bloqueosDeEstado(HorarioVersion version) {
        String laVersion = "La versión " + version.getNumeroVersion();
        return switch (version.getEstado()) {
            case EN_REVISION, EXPORTADA -> List.of();
            case BORRADOR -> List.of(ValidacionMensaje.error("VERSION_EN_BORRADOR",
                    laVersion + " está en borrador. Ciérrala para exportarla: después ya no se podrá editar."));
            case APROBADA, RECHAZADA -> List.of(ValidacionMensaje.error("VERSION_FINALIZADA",
                    laVersion + " ya está " + version.getEstado().getFrase()
                            + ". Para enviar cambios, crea una versión nueva."));
        };
    }

    private List<ClaseProgramada> clasesDeCarrera(HorarioVersion version, UUID carreraId) {
        return claseProgramadaRepository.findDistinctByHorarioVersionId(version.getId())
                .stream()
                .filter(c -> c.getCarreras().stream().anyMatch(carrera -> carrera.getId().equals(carreraId)))
                .collect(java.util.stream.Collectors.toList());
    }

    private String nombreArchivo(String solicitado) {
        if (solicitado == null || solicitado.isBlank()) {
            return "documentoParaSalaDocente.xlsx";
        }
        return solicitado.endsWith(".xlsx") ? solicitado : solicitado + ".xlsx";
    }

    @Transactional
    public void importarRevision(MultipartFile archivo) {
        try (Workbook workbook = WorkbookFactory.create(archivo.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);

                for (int i = 3; i <= sheet.getLastRowNum(); i++) {
                    Row row = sheet.getRow(i);
                    if (row == null) continue;

                    String estadoRevision = row.getCell(20).getStringCellValue();
                    String claseId = row.getCell(21).getStringCellValue();

                    ClaseProgramada clase = claseProgramadaRepository.findById(UUID.fromString(claseId))
                            .orElseThrow(() -> new RecursoNoEncontradoException("Clase no encontrada: " + claseId));
                    if (clase.getCarreras().stream().noneMatch(accesoService::puedeEditar)) {
                        throw new AccessDeniedException("La revisión incluye clases de una carrera que no coordinas.");
                    }
                    HorarioVersion version = clase.getHorarioVersion();
                    if (version.getEstado() != EstadoVersion.EXPORTADA) {
                        throw new ReglaHorarioException(List.of(ValidacionMensaje.error("REVISION_FUERA_DE_TIEMPO",
                                "La revisión es de la versión " + version.getNumeroVersion() + ", que está "
                                        + version.getEstado().getFrase()
                                        + ". Solo se importa la revisión de una versión exportada.")));
                    }

                    if ("APROBADO".equalsIgnoreCase(estadoRevision)) {
                        clase.setEstado(EstadoClase.APROBADO);
                    } else if ("RECHAZADO".equalsIgnoreCase(estadoRevision)) {
                        clase.setEstado(EstadoClase.RECHAZADO);
                    }

                    // Leer Aula (columna 13)
                    org.apache.poi.ss.usermodel.Cell aulaCell = row.getCell(13);
                    if (aulaCell != null) {
                        String aula = "";
                        try {
                            aula = aulaCell.getStringCellValue();
                        } catch (Exception ex) {
                            aula = aulaCell.toString();
                        }
                        if (aula != null) {
                            clase.setAmbiente(aula.trim());
                        }
                    }

                    // Leer Observacion (columna 19)
                    org.apache.poi.ss.usermodel.Cell obsCell = row.getCell(19);
                    if (obsCell != null) {
                        String observacion = "";
                        try {
                            observacion = obsCell.getStringCellValue();
                        } catch (Exception ex) {
                            // in case it's numeric or other type
                            observacion = obsCell.toString();
                        }
                        if (observacion != null && !observacion.trim().isEmpty()) {
                            clase.setObservaciones(observacion.trim());
                        }
                    }
                }
        } catch (AccessDeniedException | RecursoNoEncontradoException | ReglaHorarioException e) {
            throw e;
        } catch (Exception e) {
          throw new IllegalStateException("No se pudo importar la revisión del archivo.", e);
        }
    }
}
