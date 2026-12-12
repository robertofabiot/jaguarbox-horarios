package org.uam.sistemahorarios.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.uam.sistemahorarios.dto.ClaseDeDocenteNoDisponible;
import org.uam.sistemahorarios.dto.DocenteNoDisponibleConClases;
import org.uam.sistemahorarios.dto.DocenteResumen;
import org.uam.sistemahorarios.dto.ErrorDeFila;
import org.uam.sistemahorarios.dto.ResumenImportacionDocentes;
import org.uam.sistemahorarios.dto.ValidacionMensaje;
import org.uam.sistemahorarios.entity.ClaseProgramada;
import org.uam.sistemahorarios.entity.Docente;
import org.uam.sistemahorarios.entity.PeriodoAcademico;
import org.uam.sistemahorarios.enums.ConEtiqueta;
import org.uam.sistemahorarios.enums.EstadoCivil;
import org.uam.sistemahorarios.enums.GradoAcademico;
import org.uam.sistemahorarios.enums.Sexo;
import org.uam.sistemahorarios.exception.ReglaHorarioException;
import org.uam.sistemahorarios.repository.ClaseProgramadaRepository;
import org.uam.sistemahorarios.repository.DocenteRepository;

/**
 * Importa la lista de docentes de un período desde un .xlsx. Tiene dos pasos con el mismo archivo:
 * revisar (no guarda nada y devuelve el resumen) y confirmar (aplica). Una lista con errores no se
 * confirma, para que nadie quede no disponible por un error de tipeo.
 */
@Service
@RequiredArgsConstructor
public class ImportacionDocentesService {
    private static final Pattern CORREO = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern ENTERO = Pattern.compile("^\\d{1,9}$");
    private static final String NO_SE_PUDO_LEER = "No se pudo leer el archivo. Usa la plantilla en formato .xlsx.";

    private final DocenteRepository docenteRepository;
    private final ClaseProgramadaRepository claseProgramadaRepository;
    private final DocentesDelPeriodo docentesDelPeriodo;

    /** Las columnas de la plantilla, en su orden. Un asterisco en el encabezado marca las obligatorias. */
    private enum Columna {
        CORREO("Correo institucional", true, 100),
        NOMBRES("Nombres", true, 100),
        APELLIDOS("Apellidos", true, 100),
        CEDULA("Cédula", false, 20),
        GRADO("Grado académico", true, 0),
        SEXO("Sexo", true, 0),
        ESTADO_CIVIL("Estado civil", true, 0),
        TELEFONO("Teléfono", false, 20),
        DOMICILIO("Domicilio", false, 255),
        EXP_DOCENTE("Experiencia docente", false, 0),
        EXP_LABORAL("Experiencia laboral", false, 0);

        private final String nombre;
        private final boolean obligatoria;
        private final int maximo;

        Columna(String nombre, boolean obligatoria, int maximo) {
            this.nombre = nombre;
            this.obligatoria = obligatoria;
            this.maximo = maximo;
        }

        String encabezado() {
            return obligatoria ? nombre + "*" : nombre;
        }
    }

    /** Una fila de la lista que pasó todas las validaciones. Las celdas opcionales vacías son null. */
    private record Fila(int fila, String correo, String nombres, String apellidos, String cedula,
                        GradoAcademico grado, Sexo sexo, EstadoCivil estadoCivil, String telefono,
                        String domicilio, Integer expDocente, Integer expLaboral) {
    }

    private record Lectura(List<Fila> filas, List<ErrorDeFila> errores) {
    }

    /** Una fila válida y el docente que ya existe con ese correo, o null si es nuevo. */
    private record Clasificada(Fila fila, Docente existente, boolean cambia) {
    }

    private record Analisis(PeriodoAcademico periodo, List<Clasificada> filas, List<ErrorDeFila> errores,
                            List<Docente> noDisponibles) {
    }

    @Transactional(readOnly = true)
    public ResumenImportacionDocentes revisar(UUID periodoId, MultipartFile archivo) {
        Analisis analisis = analizar(periodoId, archivo);
        return resumen(analisis, false, Map.of());
    }

    @Transactional
    public ResumenImportacionDocentes confirmar(UUID periodoId, MultipartFile archivo) {
        Analisis analisis = analizar(periodoId, archivo);
        if (!analisis.errores().isEmpty()) {
            throw new ReglaHorarioException(List.of(ValidacionMensaje.error("IMPORTACION_CON_ERRORES",
                    "La lista tiene " + analisis.errores().size()
                            + " fila(s) con errores. Corrígelas y vuelve a revisarla.")));
        }
        List<Docente> todos = new ArrayList<>();
        Map<Fila, UUID> idsDeNuevos = new HashMap<>();
        for (Clasificada clasificada : analisis.filas()) {
            Fila fila = clasificada.fila();
            Docente docente = clasificada.existente();
            if (docente == null) {
                docente = docenteRepository.save(nuevo(fila));
                idsDeNuevos.put(fila, docente.getId());
            } else if (clasificada.cambia()) {
                aplicar(docente, fila);
                docente = docenteRepository.save(docente);
            }
            todos.add(docente);
        }
        docentesDelPeriodo.reemplazarLista(analisis.periodo(), todos);
        return resumen(analisis, true, idsDeNuevos);
    }

    /** La plantilla de la lista: una hoja de datos con un ejemplo y otra con los valores válidos. */
    public byte[] plantilla() {
        try (Workbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Font negrita = libro.createFont();
            negrita.setBold(true);
            var estilo = libro.createCellStyle();
            estilo.setFont(negrita);

            Sheet datos = libro.createSheet("Docentes");
            Row encabezados = datos.createRow(0);
            Columna[] columnas = Columna.values();
            for (Columna columna : columnas) {
                Cell celda = encabezados.createCell(columna.ordinal());
                celda.setCellValue(columna.encabezado());
                celda.setCellStyle(estilo);
            }
            String[] ejemplo = {"ana.ejemplo@uam.edu.ni", "Ana", "Ejemplo", "0010101900001A", "Maestría", "Femenino",
                    "Soltero(a)", "5555-5555", "Managua", "5", "3"};
            Row fila = datos.createRow(1);
            for (int i = 0; i < ejemplo.length; i++) {
                fila.createCell(i).setCellValue(ejemplo[i]);
            }
            for (int i = 0; i < columnas.length; i++) {
                datos.autoSizeColumn(i);
            }

            Sheet valores = libro.createSheet("Valores");
            List<ConEtiqueta[]> enums = List.of(GradoAcademico.values(), Sexo.values(), EstadoCivil.values());
            String[] titulos = {Columna.GRADO.nombre, Columna.SEXO.nombre, Columna.ESTADO_CIVIL.nombre};
            Row titulosFila = valores.createRow(0);
            for (int i = 0; i < titulos.length; i++) {
                Cell celda = titulosFila.createCell(i);
                celda.setCellValue(titulos[i]);
                celda.setCellStyle(estilo);
            }
            for (int columna = 0; columna < enums.size(); columna++) {
                ConEtiqueta[] opciones = enums.get(columna);
                for (int i = 0; i < opciones.length; i++) {
                    Row destino = valores.getRow(i + 1) != null ? valores.getRow(i + 1) : valores.createRow(i + 1);
                    destino.createCell(columna).setCellValue(opciones[i].getEtiqueta());
                }
                valores.autoSizeColumn(columna);
            }
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo generar la plantilla.", exception);
        }
    }

    // --- análisis ---

    private Analisis analizar(UUID periodoId, MultipartFile archivo) {
        PeriodoAcademico periodo = docentesDelPeriodo.periodo(periodoId);
        Lectura lectura = leer(archivo);
        List<Clasificada> filas = new ArrayList<>();
        Set<UUID> enLaLista = new HashSet<>();
        for (Fila fila : lectura.filas()) {
            Docente existente = docenteRepository.findByCorreoInstitucionalIgnoreCase(fila.correo()).orElse(null);
            if (existente != null) {
                enLaLista.add(existente.getId());
            }
            filas.add(new Clasificada(fila, existente, existente != null && cambia(existente, fila)));
        }
        List<Docente> noDisponibles = docenteRepository.findAllByOrderByApellidosAscNombresAsc().stream()
                .filter(docente -> !enLaLista.contains(docente.getId()))
                .toList();
        return new Analisis(periodo, filas, lectura.errores(), noDisponibles);
    }

    private ResumenImportacionDocentes resumen(Analisis analisis, boolean confirmada, Map<Fila, UUID> idsDeNuevos) {
        List<DocenteResumen> nuevos = new ArrayList<>();
        List<DocenteResumen> actualizados = new ArrayList<>();
        List<DocenteResumen> sinCambios = new ArrayList<>();
        for (Clasificada clasificada : analisis.filas()) {
            Fila fila = clasificada.fila();
            if (clasificada.existente() == null) {
                nuevos.add(new DocenteResumen(idsDeNuevos.get(fila), fila.nombres() + " " + fila.apellidos(), fila.correo()));
            } else if (clasificada.cambia()) {
                actualizados.add(resumen(clasificada.existente()));
            } else {
                sinCambios.add(resumen(clasificada.existente()));
            }
        }
        List<DocenteResumen> noDisponibles = analisis.noDisponibles().stream().map(ImportacionDocentesService::resumen).toList();
        List<DocenteNoDisponibleConClases> conClases = new ArrayList<>();
        for (Docente docente : analisis.noDisponibles()) {
            List<ClaseProgramada> clases = claseProgramadaRepository.delDocenteEnPeriodo(docente.getId(), analisis.periodo().getId());
            if (!clases.isEmpty()) {
                conClases.add(new DocenteNoDisponibleConClases(resumen(docente), clases.stream()
                        .map(clase -> new ClaseDeDocenteNoDisponible(
                                clase.getMateria().getNombre(),
                                clase.getNumeroGrupo(),
                                clase.getHorarioVersion().getCarrera().descripcionCorta(),
                                clase.getHorarioVersion().getNumeroVersion()))
                        .toList()));
            }
        }
        return new ResumenImportacionDocentes(analisis.periodo().getNombre(), confirmada, nuevos, actualizados,
                sinCambios, noDisponibles, conClases, analisis.errores());
    }

    private static DocenteResumen resumen(Docente docente) {
        return new DocenteResumen(docente.getId(), docente.getNombres() + " " + docente.getApellidos(),
                docente.getCorreoInstitucional());
    }

    /** Cambia algún dato. Las celdas opcionales vacías no cambian nada. */
    private static boolean cambia(Docente docente, Fila fila) {
        return !Objects.equals(docente.getNombres(), fila.nombres())
                || !Objects.equals(docente.getApellidos(), fila.apellidos())
                || docente.getUltimoGradoAcad() != fila.grado()
                || docente.getSexo() != fila.sexo()
                || docente.getEstadoCivil() != fila.estadoCivil()
                || (fila.cedula() != null && !fila.cedula().equals(docente.getCedula()))
                || (fila.telefono() != null && !fila.telefono().equals(docente.getTelefono()))
                || (fila.domicilio() != null && !fila.domicilio().equals(docente.getDomicilio()))
                || (fila.expDocente() != null && !fila.expDocente().equals(docente.getExpDocente()))
                || (fila.expLaboral() != null && !fila.expLaboral().equals(docente.getExpLaboral()));
    }

    private static void aplicar(Docente docente, Fila fila) {
        docente.setNombres(fila.nombres());
        docente.setApellidos(fila.apellidos());
        docente.setUltimoGradoAcad(fila.grado());
        docente.setSexo(fila.sexo());
        docente.setEstadoCivil(fila.estadoCivil());
        if (fila.cedula() != null) {
            docente.setCedula(fila.cedula());
        }
        if (fila.telefono() != null) {
            docente.setTelefono(fila.telefono());
        }
        if (fila.domicilio() != null) {
            docente.setDomicilio(fila.domicilio());
        }
        if (fila.expDocente() != null) {
            docente.setExpDocente(fila.expDocente());
        }
        if (fila.expLaboral() != null) {
            docente.setExpLaboral(fila.expLaboral());
        }
    }

    private static Docente nuevo(Fila fila) {
        Docente docente = new Docente();
        docente.setCorreoInstitucional(fila.correo());
        aplicar(docente, fila);
        return docente;
    }

    // --- lectura del archivo ---

    private Lectura leer(MultipartFile archivo) {
        try (Workbook libro = abrir(archivo)) {
            return leerHoja(libro.getSheetAt(0), libro.getCreationHelper().createFormulaEvaluator());
        } catch (IOException exception) {
            throw new IllegalArgumentException(NO_SE_PUDO_LEER, exception);
        }
    }

    private static Workbook abrir(MultipartFile archivo) {
        try {
            Workbook libro = new XSSFWorkbook(archivo.getInputStream());
            if (libro.getNumberOfSheets() == 0) {
                libro.close();
                throw new IllegalArgumentException(NO_SE_PUDO_LEER);
            }
            return libro;
        } catch (Exception exception) {
            throw new IllegalArgumentException(NO_SE_PUDO_LEER, exception);
        }
    }

    private Lectura leerHoja(Sheet hoja, FormulaEvaluator evaluador) {
        Map<Columna, Integer> posiciones = posiciones(hoja.getRow(0));
        List<Fila> filas = new ArrayList<>();
        List<ErrorDeFila> errores = new ArrayList<>();
        Map<String, Integer> correos = new HashMap<>();
        Map<String, Integer> cedulas = new HashMap<>();
        int conDatos = 0;
        for (int indice = 1; indice <= hoja.getLastRowNum(); indice++) {
            Row row = hoja.getRow(indice);
            if (row == null) {
                continue;
            }
            Map<Columna, String> valores = new EnumMap<>(Columna.class);
            for (Map.Entry<Columna, Integer> posicion : posiciones.entrySet()) {
                String valor = texto(row.getCell(posicion.getValue()), evaluador);
                if (valor != null) {
                    valores.put(posicion.getKey(), valor);
                }
            }
            if (valores.isEmpty()) {
                continue;
            }
            conDatos++;
            int numero = indice + 1;
            List<String> problemas = new ArrayList<>();
            Fila fila = validar(numero, valores, problemas, correos, cedulas);
            if (problemas.isEmpty()) {
                filas.add(fila);
            } else {
                problemas.forEach(problema -> errores.add(new ErrorDeFila(numero, problema)));
            }
        }
        if (conDatos == 0) {
            throw new IllegalArgumentException("La lista no tiene docentes.");
        }
        return new Lectura(filas, errores);
    }

    private static Map<Columna, Integer> posiciones(Row encabezados) {
        Map<String, Integer> porNombre = new HashMap<>();
        if (encabezados != null) {
            for (Cell celda : encabezados) {
                String texto = texto(celda, null);
                if (texto != null) {
                    porNombre.putIfAbsent(normalizar(texto), celda.getColumnIndex());
                }
            }
        }
        Map<Columna, Integer> posiciones = new EnumMap<>(Columna.class);
        for (Columna columna : Columna.values()) {
            Integer posicion = porNombre.get(normalizar(columna.nombre));
            if (posicion == null && columna.obligatoria) {
                throw new IllegalArgumentException("Falta la columna " + columna.encabezado() + " en la lista.");
            }
            if (posicion != null) {
                posiciones.put(columna, posicion);
            }
        }
        return posiciones;
    }

    /** Valida una fila acumulando todos sus problemas. Devuelve la fila si no hubo ninguno. */
    private Fila validar(int numero, Map<Columna, String> valores, List<String> problemas,
                         Map<String, Integer> correos, Map<String, Integer> cedulas) {
        for (Columna columna : Columna.values()) {
            String valor = valores.get(columna);
            if (valor == null) {
                if (columna.obligatoria) {
                    problemas.add("Falta el dato " + columna.nombre + ".");
                }
            } else if (columna.maximo > 0) {
                String comparado = columna == Columna.CEDULA ? Docente.normalizarCedula(valor) : valor;
                if (comparado.length() > columna.maximo) {
                    problemas.add(columna.nombre + " tiene más de " + columna.maximo + " caracteres.");
                }
            }
        }
        String correo = valores.get(Columna.CORREO);
        boolean correoValido = correo != null && CORREO.matcher(correo).matches();
        if (correo != null && !correoValido) {
            problemas.add("El correo " + correo + " no es válido.");
        }
        GradoAcademico grado = enumeracion(GradoAcademico.class, Columna.GRADO, valores, problemas);
        Sexo sexo = enumeracion(Sexo.class, Columna.SEXO, valores, problemas);
        EstadoCivil estadoCivil = enumeracion(EstadoCivil.class, Columna.ESTADO_CIVIL, valores, problemas);
        Integer expDocente = entero(Columna.EXP_DOCENTE, valores, problemas);
        Integer expLaboral = entero(Columna.EXP_LABORAL, valores, problemas);
        String cedula = Docente.normalizarCedula(valores.get(Columna.CEDULA));

        if (correoValido) {
            Integer primera = correos.putIfAbsent(correo.toLowerCase(), numero);
            if (primera != null) {
                problemas.add("El correo " + correo + " se repite en la fila " + primera + ".");
            } else {
                problemasDeLaBase(correo, cedula, problemas);
            }
        }
        if (cedula != null) {
            Integer primera = cedulas.putIfAbsent(cedula, numero);
            if (primera != null) {
                problemas.add("La cédula " + Docente.cedulaLegible(cedula) + " se repite en la fila " + primera + ".");
            }
        }
        if (!problemas.isEmpty()) {
            return null;
        }
        return new Fila(numero, correo, valores.get(Columna.NOMBRES), valores.get(Columna.APELLIDOS), cedula, grado,
                sexo, estadoCivil, valores.get(Columna.TELEFONO), valores.get(Columna.DOMICILIO), expDocente, expLaboral);
    }

    private void problemasDeLaBase(String correo, String cedula, List<String> problemas) {
        boolean existe = docenteRepository.findByCorreoInstitucionalIgnoreCase(correo).isPresent();
        if (!existe && docenteRepository.existeBorradoConCorreo(correo)) {
            problemas.add("El correo " + correo + " es de un docente borrado. Usa otro correo o pide que lo restauren.");
        }
        if (cedula != null) {
            docenteRepository.findByCedula(cedula)
                    .filter(otro -> !otro.getCorreoInstitucional().equalsIgnoreCase(correo))
                    .ifPresent(otro -> problemas.add("La cédula " + Docente.cedulaLegible(cedula) + " ya la tiene "
                            + otro.getNombres() + " " + otro.getApellidos() + ", con otro correo."));
        }
    }

    private static <E extends Enum<E> & ConEtiqueta> E enumeracion(Class<E> tipo, Columna columna,
                                                                   Map<Columna, String> valores, List<String> problemas) {
        String valor = valores.get(columna);
        if (valor == null) {
            return null;
        }
        String buscado = normalizar(valor);
        for (E opcion : tipo.getEnumConstants()) {
            if (aceptados(opcion).contains(buscado)) {
                return opcion;
            }
        }
        List<String> etiquetas = new ArrayList<>();
        for (E opcion : tipo.getEnumConstants()) {
            etiquetas.add(opcion.getEtiqueta());
        }
        problemas.add(columna.nombre + ": \"" + valor + "\" no es un valor válido. Usa: " + String.join(", ", etiquetas) + ".");
        return null;
    }

    /** El nombre, la etiqueta y, si la etiqueta termina en (a), la etiqueta sin el sufijo en masculino y femenino. */
    private static <E extends Enum<E> & ConEtiqueta> Set<String> aceptados(E opcion) {
        Set<String> aceptados = new LinkedHashSet<>();
        aceptados.add(normalizar(opcion.name()));
        String etiqueta = normalizar(opcion.getEtiqueta());
        aceptados.add(etiqueta);
        if (etiqueta.endsWith("o(a)")) {
            String base = etiqueta.substring(0, etiqueta.length() - 4);
            aceptados.add(base + "o");
            aceptados.add(base + "a");
        }
        return aceptados;
    }

    private static Integer entero(Columna columna, Map<Columna, String> valores, List<String> problemas) {
        String valor = valores.get(columna);
        if (valor == null) {
            return null;
        }
        if (!ENTERO.matcher(valor).matches()) {
            problemas.add(columna.nombre + " debe ser un número entero mayor o igual a 0.");
            return null;
        }
        return Integer.valueOf(valor);
    }

    /** El texto de una celda, sin espacios sobrantes. Una celda numérica entera no lleva decimales. */
    private static String texto(Cell celda, FormulaEvaluator evaluador) {
        if (celda == null) {
            return null;
        }
        String texto;
        CellType tipo = celda.getCellType();
        if (tipo == CellType.FORMULA && evaluador != null) {
            CellValue valor = evaluador.evaluate(celda);
            texto = valor == null ? null : switch (valor.getCellType()) {
                case NUMERIC -> numero(valor.getNumberValue());
                case STRING -> valor.getStringValue();
                case BOOLEAN -> String.valueOf(valor.getBooleanValue());
                default -> null;
            };
        } else {
            texto = switch (tipo) {
                case NUMERIC -> numero(celda.getNumericCellValue());
                case STRING -> celda.getStringCellValue();
                case BOOLEAN -> String.valueOf(celda.getBooleanCellValue());
                default -> null;
            };
        }
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }

    private static String numero(double valor) {
        return valor == Math.rint(valor) && Math.abs(valor) < 1e15
                ? String.valueOf((long) valor)
                : BigDecimal.valueOf(valor).toPlainString();
    }

    /** Sin tildes, en minúsculas, sin asteriscos y con los espacios sobrantes quitados. */
    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace("*", "")
                .toLowerCase()
                .replaceAll("\\s+", " ")
                .trim();
    }
}
