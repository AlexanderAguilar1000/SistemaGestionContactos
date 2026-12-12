# Sistema de Gestión de Contactos

Aplicación web para que una pequeña empresa gestione los contactos de sus clientes y proveedores (nombres y apellidos, DNI, teléfonos, correos, foto y tipo). Solo entran usuarios registrados y la sesión se mantiene hasta que la persona la cierra.

Es un monolito en capas (controlador → servicio → repositorio) con vistas renderizadas en el servidor.

## Estado del proyecto

El desarrollo sigue las especificaciones de `specs/`. Las tareas hechas y pendientes están en `specs/*/tasks.md` y `specs/002-tipo-de-contacto/task1.md`.

**Ya funciona**
- Inicio y cierre de sesión, sesión persistente de 7 días renovada con cada uso, y protección de todas las rutas (RF-01, 03, 04, 05).
- Administrador inicial creado desde variables de entorno (RF-06).
- Crear, ver, listar, buscar, editar y eliminar contactos, con todas sus validaciones (RF-09 a RF-13, RF-15 a RF-18).
- Foto: se acepta solo JPEG o PNG por su contenido real y hasta 2 MB, y solo la ven usuarios con sesión (RF-14, parcial).
- Tipo de contacto (cliente, proveedor o ambos) y filtro por tipo en la lista (RF-19, RF-20).

**Pendiente (no está implementado)**
- RF-02: bloqueo de la cuenta tras 5 intentos fallidos. Las columnas existen en la base, pero la lógica no.
- RF-07 y RF-08: pantallas para crear, desactivar y reactivar usuarios. Hoy el único usuario es el administrador inicial.
- RF-17 (parcial): el aviso de "contacto modificado por otra persona". La entidad ya tiene `@Version`, pero el formulario aún no envía la versión.
- RF-14 (parcial): rechazar imágenes de más de 4000 × 4000 px o dañadas, recodificar la foto para quitar metadatos, mantener, reemplazar o quitar la foto al editar, y mostrar "Supera 2 MB" cuando el servidor corta la petición.
- Comprobaciones finales: logs sin datos personales, medición con 10 000 contactos y verificación manual de la sesión.

## Cómo levantar el proyecto

### Requisitos
- Java 21
- PostgreSQL (se probó con el puerto 5412 del ejemplo; puede ser otro)
- No hace falta instalar Maven: el proyecto incluye el Maven Wrapper (`mvnw`).

### 1. Crear las bases de datos
Crea un usuario y dos bases: una para desarrollo y otra, distinta, para las pruebas. Con `psql` como administrador de PostgreSQL:

```sql
CREATE USER usuario_ejemplo WITH PASSWORD 'cambiar_esta_clave';
CREATE DATABASE contactos OWNER usuario_ejemplo;
CREATE DATABASE contactos_test OWNER usuario_ejemplo;
```

No hay que crear tablas a mano: `schema.sql` las crea al arrancar y se puede ejecutar varias veces sin dañar nada.

### 2. Configurar las variables de entorno
Desde `sistemagestioncontactosbackend/`, copia el archivo de ejemplo y pon tus valores:

```powershell
Copy-Item .env.example .env
```

| Variable | Para qué sirve |
|---|---|
| `DB_URL_CONTACTOS` | URL JDBC de la base de desarrollo |
| `DB_USERNAME_CONTACTOS`, `DB_PASSWORD_CONTACTOS` | Credenciales de la base |
| `DB_URL_CONTACTOS_TEST` | URL de la base de pruebas (debe ser distinta de la de desarrollo) |
| `ADMIN_NOMBRE`, `ADMIN_CORREO`, `ADMIN_CONTRASENA` | Administrador inicial. La clave lleva de 8 a 64 caracteres, con letras y números |
| `COOKIE_SECURE` | `true` en producción (la cookie viaja solo por HTTPS). `false` para trabajar en local por HTTP |

El archivo `.env` no se sube a Git. Si faltan las variables del administrador o su clave es débil, la aplicación no arranca.

### 3. Crear el usuario de prueba
No hay registro público. Al arrancar con la base sin ningún administrador, la aplicación crea uno con los valores `ADMIN_*` del `.env`, con la contraseña cifrada con BCrypt. Ese es el usuario de prueba: entra con `ADMIN_CORREO` y `ADMIN_CONTRASENA`. Si ya existe un administrador, esas variables se ignoran, así que al reiniciar no se crea otro.

### 4. Ejecutar
Desde `sistemagestioncontactosbackend/`:

```powershell
.\mvnw.cmd spring-boot:run
```

(En Linux o macOS: `./mvnw spring-boot:run`.) Abre `http://localhost:8080`, que lleva al inicio de sesión.

### 5. Pruebas
```powershell
.\mvnw.cmd test
```
Necesitan PostgreSQL en marcha y usan la base de `DB_URL_CONTACTOS_TEST`, nunca la de desarrollo.

## Reglas de negocio y por qué

### Contactos (spec 001)
| Regla | Por qué |
|---|---|
| El DNI son exactamente 8 dígitos y no se repite entre contactos. La unicidad también la impone la base. | Evita los duplicados, que era el problema de las hojas de cálculo. La restricción en la base cubre el caso de dos personas que registran el mismo DNI a la vez. |
| Obligatorios: primer nombre, apellido paterno, DNI, al menos 1 teléfono y al menos 1 correo. Opcionales: segundo nombre, apellido materno y foto. Máximo 5 teléfonos y 5 correos. | Un contacto sin medio de contacto no sirve para el negocio. El tope evita datos absurdos. |
| Nombres y apellidos: letras (con tildes, ñ y ü), espacios, apóstrofes y guiones, hasta 50 caracteres. Se quitan los espacios sobrantes. | Acepta nombres reales del Perú y limpia los errores de tecleo. |
| Teléfono peruano: móvil de 9 dígitos que empieza en 9, o fijo con código de área (01 + 7 dígitos en Lima, 0XX + 6 dígitos en provincias). Se admite `+51` o `51`, espacios y guiones. Se guarda solo con dígitos. | Un solo formato guardado permite detectar duplicados aunque se escriban distinto. |
| Un mismo contacto no puede repetir un teléfono ni un correo. Contactos distintos sí pueden compartirlos. | La central de una empresa la comparten varias personas. |
| Correos: formato válido, hasta 254 caracteres, guardados en minúsculas. | `A@x.com` y `a@x.com` son la misma dirección. |
| Foto: JPEG o PNG según su contenido real (no la extensión ni el tipo que declara el navegador), de 1 byte a 2 MB, sin usar el nombre original. | Un archivo renombrado puede ser un ejecutable. Guardar con nombre propio evita usar texto del usuario como ruta. |
| La lista va de 10 en 10, ordenada por apellidos y nombre. La búsqueda por DNI es por prefijo y por nombre o apellido es por coincidencia parcial, sin distinguir mayúsculas ni tildes. | "perez" encuentra a "Pérez". |
| Eliminar pide confirmación y borra el contacto, sus teléfonos, correos y foto. El DNI queda libre. | Evita borrados por error. No se guarda historial (fuera de alcance). |

### Tipo de contacto (spec 002)
| Regla | Por qué |
|---|---|
| Todo contacto es Cliente, Proveedor o Ambos. El formulario no preselecciona ninguno, y sin tipo o con uno inventado se rechaza con "Elige el tipo de contacto". | Obliga a decidir. Un valor por defecto guardaría "Cliente" sin que nadie lo piense. |
| La base impone `NOT NULL` y `CHECK` sobre el tipo. | Aunque el servidor falle, la base no guarda un tipo inválido. |
| Los contactos anteriores a esta spec quedan como Cliente. | La migración los rellena en la misma sentencia de `schema.sql`. Si alguno era proveedor, se corrige desde la edición. |
| Filtro de la lista: Todos, Cliente (incluye a Ambos) o Proveedor (incluye a Ambos). Un valor no reconocido se trata como Todos. | Quien busca clientes también quiere ver a quienes son ambas cosas. |
| El filtro se combina con la búsqueda. Al cambiarlo se vuelve a la página 1, y al pasar de página se conserva. | Evita quedarse en una página que ya no existe. |

### Usuarios y acceso
- No hay auto-registro. Los roles son ADMIN y USUARIO.
- Contraseña de 8 a 64 caracteres con al menos una letra y un número, y como máximo 72 bytes en UTF-8. BCrypt solo usa los primeros 72 bytes, así que en vez de recortar en silencio se rechaza.
- El correo se compara sin distinguir mayúsculas y el mensaje de error es siempre "Correo o contraseña incorrectos", sin revelar cuál dato falló.

## Decisiones principales

- **Stack:** Java 21, Spring Boot 4.2.0, Spring Web MVC, Spring Data JPA, Spring Security, Spring Session JDBC, Thymeleaf, validación de beans y PostgreSQL. Es el que mejor conozco y trae todo lo necesario sin dependencias extra. Detalle en `AGENTS.md`.
- **Estructura:** un solo proyecto Maven en `sistemagestioncontactosbackend/`, organizado por módulo (`contacto`, `foto`, `usuario`, `seguridad`, `config`), cada uno con sus capas `controller`, `service`, `repository`, `model` y `dto`. Los controladores no contienen reglas ni acceden a repositorios, y los formularios usan DTOs, nunca entidades.
- **Modelo de datos:** tablas `usuario`, `contacto`, `telefono`, `correo_contacto`, `foto_contacto`, y `spring_session` con `spring_session_attributes`. `schema.sql` las crea al arrancar con `CREATE TABLE IF NOT EXISTS`, y Hibernate solo valida (`ddl-auto=validate`), de modo que si una entidad no coincide con la tabla, la aplicación no arranca. La foto va en una tabla aparte, como `bytea`, para que la lista y el detalle no carguen sus bytes. Teléfonos y correos están en tablas hijas con borrado en cascada. Para ordenar sin importar tildes se usa la colación `es-x-icu`.
- **Sesión persistente:** las sesiones se guardan en PostgreSQL con Spring Session JDBC, así que sobreviven a un reinicio del servidor. El plazo es de 7 días de inactividad. La cookie dura lo mismo y se renueva con cada petición, así que sigue viva al cerrar el navegador. Es `HttpOnly`, `SameSite=Lax` y `Secure` cuando `COOKIE_SECURE=true`. Al cerrar sesión, la sesión se borra de la base.
- **Seguridad:**
  - Toda ruta, incluidas las fotos, exige sesión salvo el login y su hoja de estilo. CSRF está activo.
  - Contraseñas con BCrypt, nunca en texto plano ni en logs.
  - Validación siempre en el servidor. La de pantalla es solo apoyo.
  - El tipo de la foto se decide por su contenido, y no se usa el nombre del archivo.
  - Los logs no muestran SQL ni el detalle de errores de PostgreSQL, que podría incluir un DNI.
  - Las claves viven en `.env`, que no se sube. Solo se versiona `.env.example`, con valores ficticios.

## Cómo trabajé con la IA

- **Agente y método:** usé Claude Code dentro de VS Code, con desarrollo guiado por especificaciones. Primero escribí las reglas del proyecto (`AGENTS.md`, `CLAUDE.md` y `docs/constitution.md`), luego una spec con requisitos en notación EARS (`spec.md`, `spec_2.md`), después un plan técnico (`plan.md`) y por último tareas pequeñas (`tasks.md`), cada una con su criterio de "hecho cuando". El agente no implementa nada que no esté en la spec y, si falta una regla, la propone y espera mi respuesta.
- **Para qué la usé:** redactar y refinar specs y planes, implementar tarea por tarea y escribir las pruebas de cada regla.
- **Qué corregí o descarté:**
  - **Modelo de datos sin el tipo de contacto.** La IA propuso un modelo con los datos básicos del contacto (nombres, apellidos, DNI, teléfonos, correos y foto), pero no consideraba si el contacto es cliente o proveedor, que es justo lo que la empresa necesita distinguir. Lo detecté al revisar el modelo, lo agregué y lo convertí en la spec 002: columna `tipo_contacto` con `NOT NULL` y `CHECK`, formulario sin tipo preseleccionado y filtro en la lista.
  - **Estructura de carpetas desordenada.** Al generar el código del módulo `usuario`, la IA iba a dejar todas las clases juntas en una sola carpeta (`UsuarioDto`, `UsuarioRepository`, el servicio, etc.). Eso se vuelve difícil de mantener a medida que el proyecto crece. Lo corregí: dentro de `usuario/` creé las subcarpetas `controller`, `dto`, `model`, `repository` y `service`, y apliqué la misma organización a los demás módulos (`contacto`, `foto`, `seguridad`). Así cada clase se encuentra por su responsabilidad y se respeta la separación en capas.
- **Cómo verifiqué lo que generó:**
  - Cada regla de negocio y de acceso tiene una prueba del caso válido y otra del rechazo, y no se hace commit con pruebas fallando.
  - Las pruebas de base de datos comprueban que la base rechaza lo inválido por sí sola (DNI repetido, tipo inventado, foto `image/gif`).
  - Hay una prueba de la migración con una base que ya tenía contactos.
  - Reviso cada cambio con `git diff` y `git status` antes de aceptarlo.
- **Archivos del agente en el repositorio:** `AGENTS.md`, `CLAUDE.md`, `docs/constitution.md` y `specs/`.

## Estructura del repositorio

```
AGENTS.md, CLAUDE.md          Instrucciones para el agente
docs/constitution.md          Principios del proyecto
specs/001-.../                Spec, plan y tareas del MVP
specs/002-.../                Spec, plan y tareas del tipo de contacto
sistemagestioncontactosbackend/
  src/main/java/...           Código (contacto, foto, usuario, seguridad, config, comun)
  src/main/resources/         schema.sql, plantillas Thymeleaf, CSS
  src/test/java/...           Pruebas automatizadas
  .env.example                Variables de entorno de ejemplo
```

## Qué mejoraría con más tiempo

- Terminar lo pendiente: bloqueo por intentos fallidos, gestión de usuarios desde la interfaz, aviso de edición simultánea y el endurecimiento de la foto (dimensiones, imagen dañada, recodificación).
- Permitir que cada persona cambie su propia contraseña, y un restablecimiento de contraseña por el administrador.
- Guardar las fotos en un almacenamiento de archivos si crece el volumen, en lugar de la base de datos.
- Historial de cambios y papelera de contactos.
- Importar los contactos actuales desde las hojas de cálculo.
- Pruebas de interfaz de extremo a extremo y revisión de accesibilidad.
