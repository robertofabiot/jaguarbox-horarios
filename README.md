# JaguarBox Horarios

![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot 4.1](https://img.shields.io/badge/Spring_Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16+-4169E1?logo=postgresql&logoColor=white)
![License](https://img.shields.io/github/license/robertofabiot/jaguarbox-horarios)
![Last commit](https://img.shields.io/github/last-commit/robertofabiot/jaguarbox-horarios)

Planificador de horarios académicos. Permite armar el horario de cada carrera arrastrando materias a una cuadrícula semanal, asignar docentes, detectar choques de horario, manejar versiones del horario y exportarlo a Excel para Sala Docente (y volver a importar la revisión).

- `SistemaHorarios/`: backend, API REST con Spring Boot y PostgreSQL.
- `frontend-horarios/`: frontend con React, Vite y Tailwind.

## Correr en local

Requisitos: JDK 21, Node.js 18+ y PostgreSQL 16+.

### 1. Base de datos

Crea una base vacía llamada `SistemaHorarios`:

```bash
createdb -U postgres SistemaHorarios
```

### 2. Backend (puerto 8080)

```bash
cd SistemaHorarios
cp .env.example .env   # y pon tu contraseña de PostgreSQL en DB_PASSWORD
./mvnw spring-boot:run
```

> ⚠️ El esquema se recrea en cada arranque (`ddl-auto=create`) y se cargan datos de ejemplo: lo que guardes se borra al reiniciar el backend.

La documentación de la API queda en http://localhost:8080/swagger-ui.html.

Al arrancar se crean estos usuarios de ejemplo, todos con la contraseña de `SEED_PASSWORD`. Si la dejas vacía, se genera una aleatoria y aparece en el log.

| Correo | Rol | Ámbito |
|---|---|---|
| `admin@uam.edu.ni` | Administrador | Maneja las cuentas y ve todos los horarios |
| `decano@uam.edu.ni` | Decano | Ve los horarios de la FIA, sin editar |
| `coordinador.sis@uam.edu.ni` | Coordinador | Arma el horario de Ingeniería en Sistemas |
| `coordinador.ind@uam.edu.ni` | Coordinador | Arma el horario de Ingeniería Industrial |

La seguridad viene encendida (`SECURITY_ENABLED=true`): hay que iniciar sesión en el frontend con uno de estos usuarios. Si tu `.env` es anterior y todavía dice `SECURITY_ENABLED=false`, cámbialo a `true`.

### 3. Frontend (puerto 5173)

```bash
cd frontend-horarios
npm install
npm run dev
```

Abre http://localhost:5173.

Si el backend no corre en `http://localhost:8080`, copia `.env.example` a `.env` y cambia `VITE_API_URL`.

## Demo sin backend

`npm run dev:demo` (o `npm run build:demo`) arma el frontend con un backend simulado en el navegador, con datos de ejemplo y las mismas reglas y permisos por rol. Se entra con los usuarios de la tabla de arriba y la contraseña `demo1234`; los cambios duran hasta cerrar la pestaña. El workflow **Demo en GitHub Pages** la publica en https://robertofabiot.github.io/jaguarbox-horarios/ cuando se ejecuta a mano desde la pestaña Actions.

## Pendientes

Lo que falta (login, reglas que hoy solo valida el frontend, etc.) está en los [issues](https://github.com/robertofabiot/jaguarbox-horarios/issues).

## Licencia

[MIT](LICENSE)
