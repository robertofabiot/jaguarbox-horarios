# Sistema de Gestión de Horarios

![Language: Java](https://img.shields.io/badge/language-Java-007396)
![Language: JavaScript](https://img.shields.io/badge/language-JavaScript-F7DF1E)
![Framework: Spring Boot](https://img.shields.io/badge/framework-Spring_Boot-6DB33F)
![Framework: React](https://img.shields.io/badge/framework-React-61DAFB)
![Status: In Development](https://img.shields.io/badge/status-In_Development-orange)
![License: MIT](https://img.shields.io/badge/license-MIT-blue)

## Descripción del Proyecto

Aplicación web integral diseñada para la planificación, organización y gestión de horarios académicos. Permite administrar de manera visual y eficiente las asignaciones de docentes, materias y aulas a través de una interfaz interactiva e intuitiva basada en un tablero de arrastrar y soltar (drag-and-drop).

## Arquitectura del Sistema

El sistema está compuesto por dos módulos principales que operan de forma desacoplada y se comunican a través de una API REST.

### Backend (SistemaHorarios)
Desarrollado en **Java** bajo el marco de trabajo **Spring Boot**.
- **Base de Datos:** PostgreSQL
- **ORM:** Hibernate / Spring Data JPA
- **Seguridad:** Spring Security
- **Puerto por defecto:** 8080

### Frontend (frontend-horarios)
Desarrollado en **JavaScript** utilizando la biblioteca **React**.
- **Herramienta de construcción:** Vite
- **Estilos:** Tailwind CSS (con soporte nativo para Modo Oscuro)
- **Interacciones:** `@dnd-kit/core` para lógica de Drag and Drop
- **Iconografía:** Lucide React
- **Puerto por defecto:** 5173

## Funcionalidades Principales

- **Tablero Interactivo:** Planificación visual de clases en una cuadrícula horaria.
- **Gestión de Entidades:** Operaciones CRUD completas para Materias, Docentes y Carreras con validaciones.
- **Buscador Inteligente:** Sistema de filtrado en tiempo real insensible a mayúsculas y acentos (normalización NFD).
- **Manejo de Estados:** Flujo de vida de asignaciones (Borrador, Registrado, Aprobado, Modificado, Enviado).
- **Mecanismo de Deshacer:** Eliminaciones controladas mediante notificaciones emergentes con margen de reversión de 5 segundos.
- **Control de Versiones:** Capacidad para crear, clonar y trabajar sobre múltiples versiones de un mismo periodo académico.
- **Exportación de Datos:** Validación de inconsistencias y generación de reportes listos para distribución.

## Instrucciones de Instalación y Ejecución

### Prerrequisitos
- Java Development Kit (JDK) 21 o superior
- Node.js 18 o superior
- PostgreSQL 16 o superior
- Maven Wrapper (incluido en el proyecto)

### Ejecución del Backend
1. Navegue al directorio del servidor:
   ```bash
   cd SistemaHorarios
   ```
2. Configure sus credenciales de base de datos en `src/main/resources/application.properties`.
3. Otorgue permisos de ejecución al wrapper e inicie el servidor:
   ```bash
   chmod +x mvnw
   ./mvnw spring-boot:run
   ```

### Ejecución del Frontend
1. Navegue al directorio del cliente:
   ```bash
   cd frontend-horarios
   ```
2. Instale las dependencias del proyecto:
   ```bash
   npm install
   ```
3. Inicie el servidor de desarrollo:
   ```bash
   npm run dev
   ```

## Estructura de Directorios

- `SistemaHorarios/`: Código fuente del servidor Java, controladores REST, modelos JPA y servicios.
- `frontend-horarios/`: Interfaz de usuario, componentes React, configuración de Tailwind y lógica de cliente.
- `docs/`: Documentación técnica y recursos adicionales del sistema.
