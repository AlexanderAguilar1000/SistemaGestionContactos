# Plan 001 — Sistema de Gestión de Contactos (MVP)

Se basa en `spec.md` (RF-01 a RF-18 y RNF-01 a RNF-08) y en `docs/constitution.md`. Cada sección indica entre corchetes los RF que cubre.

## 0. Respeto a la constitución
| Art. | Cómo se cumple |
|---|---|
| 1 Stack simple | Un solo proyecto Maven. Solo se añaden 3 dependencias que `AGENTS.md` ya declara como parte del stack (sección 5.1). No se añade ninguna otra, ni siquiera Flyway, Testcontainers o Tika, que se descartan en la sección 5. |
| 2 La spec manda | Cada módulo y cada prueba indica sus RF. Las aclaraciones necesarias se han llevado primero a la spec. |
| 3 Lógica separada | Las reglas van en servicios y validadores del dominio. Los controladores solo enlazan los formularios (DTO), llaman al servicio y eligen la vista. Las plantillas no deciden nada. |
| 4 Reglas probadas | La matriz de la sección 6 asigna a cada regla una prueba del caso válido y otra del rechazo. |
| 5 Datos íntegros | Todo vive en PostgreSQL: contactos, fotos, usuarios y sesiones. Lo que debe ser único lleva una restricción `UNIQUE` o `CHECK` en `schema.sql`. |
| 6 Español | Dominio, plantillas, mensajes y comentarios en español. Los sufijos técnicos (`Controller`, `Service`, `Repository`) quedan en inglés. |
| 7 Seguro por defecto | Todas las rutas exigen sesión salvo `/login` y `/css/**`. Contraseñas con BCrypt. Claves en variables de entorno, documentadas en `.env.example`. |

## 1. Estructura de módulos
Paquete base: `sistemagestioncontactosbackend`. El paquete se organiza por funcionalidad y, dentro de cada una, en subpaquetes por capa: `controller`, `dto`, `model`, `repository` y `service`. Cada funcionalidad crea solo los que tengan alguna clase. `config` y `comun` no son funcionalidades y no llevan subpaquetes. Las pruebas usan el mismo paquete que la clase que prueban.

```
sistemagestioncontactosbackend/
├─ config/
│  ├─ SeguridadConfig          SecurityFilterChain, rutas públicas, roles, login, logout, CSRF, cabeceras   [RF-01, RF-04, RF-05]
│  ├─ SesionConfig             cookie de sesión y su renovación con cada uso                               [RF-03]
│  └─ AppProperties            admin inicial, cookie Secure (vienen del entorno)                            [RF-06]
├─ seguridad/
│  ├─ controller/
│  │  └─ LoginController          GET /login                                                               [RF-01]
│  └─ service/
│     ├─ UsuarioDetailsService    carga el usuario por correo en minúsculas; activo y bloqueado            [RF-01, RF-02]
│     ├─ IntentosLoginListener    suma intentos fallidos, bloquea y reinicia el contador                   [RF-02]
│     ├─ ManejadorFalloLogin      traduce cada excepción al mensaje de la spec                             [RF-01, RF-02]
│     └─ AdministradorInicial     al arrancar crea el ADMIN si no existe ninguno                           [RF-06]
├─ usuario/
│  ├─ controller/
│  │  └─ UsuarioController        /usuarios/** (solo ADMIN)                                                [RF-05, RF-07, RF-08]
│  ├─ dto/
│  │  └─ UsuarioForm              datos del formulario
│  ├─ model/
│  │  └─ Usuario, Rol             entidad y enum ADMIN | USUARIO
│  ├─ repository/
│  │  └─ UsuarioRepository
│  └─ service/
│     ├─ UsuarioService           crear, desactivar (mínimo 1 ADMIN activo), reactivar, invalidar sesiones [RF-07, RF-08]
│     └─ PoliticaContrasena       8 a 64 caracteres, letra + número, hasta 72 bytes en UTF-8               [RF-07]
├─ contacto/
│  ├─ controller/
│  │  └─ ContactoController       /contactos/**                                                            [RF-09, RF-15–RF-18]
│  ├─ dto/
│  │  └─ ContactoForm, TelefonoForm, CorreoForm, ContactoResumen
│  ├─ model/
│  │  └─ Contacto, Telefono, CorreoContacto     entidades
│  ├─ repository/
│  │  └─ ContactoRepository       búsqueda paginada                                                        [RF-15]
│  └─ service/
│     ├─ ContactoService          crear, editar, eliminar, buscar, detalle y todas las reglas              [RF-09–RF-13, RF-15–RF-18]
│     ├─ NormalizadorTexto        limpia espacios, unifica la forma Unicode (NFC) y quita tildes para buscar [RF-10, RF-15]
│     └─ NormalizadorTelefono     valida y deja el número en forma nacional de 9 dígitos                   [RF-12]
├─ foto/
│  ├─ controller/
│  │  └─ FotoController           GET /contactos/{id}/foto (requiere sesión)                               [RF-05, RF-14]
│  ├─ model/
│  │  └─ FotoContacto             entidad (tabla foto_contacto, 1 a 1 con contacto)                        [RF-14, RF-17, RF-18]
│  ├─ repository/
│  │  └─ FotoContactoRepository
│  └─ service/
│     └─ FotoService              valida el tipo real, el peso y las dimensiones; recodifica               [RF-14]
└─ comun/
   ├─ ManejadorErroresGlobal   404, 403, tamaño de subida, conflictos; registra sin datos personales       [RF-14, RF-16, RNF-02]
   ├─ ReglaNegocioException, RecursoNoEncontradoException
   └─ ModeloComunAdvice        indica a las vistas si quien navega es ADMIN, para el menú

resources/
├─ schema.sql                  tablas, UNIQUE, CHECK, FK con borrado en cascada, tablas de Spring Session    [Art. 5]
├─ application.properties      sesión, cookie, subida de archivos, ddl-auto=validate
├─ templates/  login, contactos/{lista, formulario, detalle, confirmar-eliminar}, usuarios/{lista, formulario}, error/{403, 404}, fragmentos/layout
└─ static/     css/app.css (público), img/avatar.svg (requiere sesión)
```
Fuera del código:
- `.env.example` incluye las variables: `ADMIN_NOMBRE`, `ADMIN_CORREO`, `ADMIN_CONTRASENA`, `COOKIE_SECURE` y `DB_URL_CONTACTOS_TEST`.

## 2. Modelo de datos

### 2.1 Tablas en `schema.sql`, idempotente con `IF NOT EXISTS`
**usuario** [RF-01, RF-02, RF-06, RF-07, RF-08]
| columna | tipo | restricciones |
|---|---|---|
| id | bigint identity | PK |
| nombre | varchar(100) | NOT NULL |
| correo | varchar(254) | NOT NULL, UNIQUE, CHECK (correo = lower(correo)) |
| contrasena_hash | varchar(60) | NOT NULL (BCrypt) |
| rol | varchar(10) | NOT NULL, CHECK (rol IN ('ADMIN','USUARIO')) |
| activo | boolean | NOT NULL DEFAULT true |
| intentos_fallidos | int | NOT NULL DEFAULT 0, CHECK (≥ 0) |
| bloqueado_hasta | timestamptz | NULL |
| creado_en | timestamptz | NOT NULL |

**contacto** [RF-09, RF-10, RF-11, RF-14, RF-15, RF-17]
| columna | tipo | restricciones |
|---|---|---|
| id | bigint identity | PK |
| primer_nombre, apellido_paterno | varchar(50) COLLATE "es-x-icu" | NOT NULL |
| segundo_nombre, apellido_materno | varchar(50) COLLATE "es-x-icu" | NULL |
| dni | varchar(8) | NOT NULL, UNIQUE, CHECK (dni ~ '^[0-9]{8}$') |
| texto_busqueda | varchar(210) | NOT NULL: nombres y apellidos en minúsculas y sin tildes |
| version | bigint | NOT NULL DEFAULT 0: control de edición simultánea |
| creado_en, actualizado_en | timestamptz | NOT NULL |

Índice: `dni varchar_pattern_ops`, para que la búsqueda de "DNI que empieza por" use índice.

**telefono** [RF-12]: `id` PK, `contacto_id` FK → contacto ON DELETE CASCADE, `numero` varchar(9) con `CHECK (numero ~ '^(9[0-9]{8}|01[0-9]{7}|0[2-9][0-9]{7})$')`, `UNIQUE (contacto_id, numero)`.

**correo_contacto** [RF-13]: `id` PK, `contacto_id` FK ON DELETE CASCADE, `correo` varchar(254) con `CHECK (correo = lower(correo))`, `UNIQUE (contacto_id, correo)`.

**foto_contacto** [RF-14, RF-17, RF-18]
| columna | tipo | restricciones |
|---|---|---|
| contacto_id | bigint | PK, FK → contacto ON DELETE CASCADE (máximo 1 foto por contacto) |
| tipo | varchar(10) | NOT NULL, CHECK (tipo IN ('image/jpeg','image/png')) |
| datos | bytea | NOT NULL: la imagen ya recodificada |
| tamano_bytes | int | NOT NULL, CHECK (tamano_bytes BETWEEN 1 AND 2097152) |
| actualizado_en | timestamptz | NOT NULL |

- Va en una tabla aparte para que la lista y el detalle no carguen los bytes. `Contacto` no tiene una relación hacia la foto; `FotoContacto` apunta al contacto con `@MapsId`.
- `datos` se mapea como `byte[]` sin `@Lob`. En PostgreSQL, `@Lob` usa objetos grandes (`oid`), que no se borran en cascada y quedarían huérfanos.

**spring_session** y **spring_session_attributes** [RF-03, RF-04, RF-08]: el script oficial de Spring Session JDBC para PostgreSQL, adaptado con `IF NOT EXISTS`. Incluye el índice por `principal_name`, que se usa para cerrar las sesiones de un usuario desactivado.

El límite de 5 teléfonos y 5 correos lo valida el servicio. No hay restricción en la base porque no es una regla de unicidad (art. 5).

### 2.2 Ejemplo en JSON de cómo se representan los datos (todos ficticios)
```json
{
  "contacto": {
    "id": 42,
    "primerNombre": "María",
    "segundoNombre": null,
    "apellidoPaterno": "Quispe",
    "apellidoMaterno": "Ñahui",
    "dni": "01234567",
    "telefonos": ["987654321", "014567890"],
    "correos": ["maria.quispe@ejemplo.pe"],
    "foto": { "tipo": "image/jpeg", "tamanoBytes": 184320 },
    "textoBusqueda": "maria quispe nahui",
    "version": 3,
    "creadoEn": "2026-12-10T15:04:05Z",
    "actualizadoEn": "2026-12-11T09:30:00Z"
  },
  "usuario": {
    "id": 2,
    "nombre": "Ana Torres",
    "correo": "ana.torres@ejemplo.pe",
    "contrasenaHash": "$2a$12$…(60 caracteres)…",
    "rol": "USUARIO",
    "activo": true,
    "intentosFallidos": 0,
    "bloqueadoHasta": null
  }
}
```
Normalización de teléfonos [RF-12]:
| Se escribe | Se guarda |
|---|---|
| `+51 987 654 321` | `987654321` |
| `(01) 456-7890` o `+51 1 4567890` | `014567890` |
| `+51 44 123456` | `044123456` |

Al mostrarlos se les da formato.

## 3. Contrato HTTP (equivale al "contrato de la CLI")
Todas las respuestas son HTML (Thymeleaf), salvo la foto. Todos los `POST` exigen el token CSRF. Si falta o no es válido, la respuesta es 403 [RF-05].

| Método y ruta | Acceso | Entrada | Respuesta y código | RF |
|---|---|---|---|---|
| GET `/login` | público | — | 200 formulario. Si ya hay sesión, 302 a `/contactos` | RF-01 |
| POST `/login` | público | `username` (correo), `password` | 302 a `/contactos` si va bien. 302 a `/login?error` con "Correo o contraseña incorrectos" o con el mensaje de bloqueo | RF-01, RF-02 |
| POST `/logout` | sesión | — | 302 a `/login?salir`. Invalida la sesión y borra la cookie | RF-04 |
| GET `/contactos` | sesión | `q` (opcional, hasta 50), `pagina` (desde 0) | 200 lista de 10 en 10 o "No se encontraron contactos" | RF-15 |
| GET `/contactos/nuevo` | sesión | — | 200 formulario | RF-09 |
| POST `/contactos` | sesión | multipart `ContactoForm` y `foto` | 302 a `/contactos/{id}` con "Contacto registrado". Si hay errores, 200 con el formulario, errores por campo y los datos conservados | RF-09–RF-14 |
| GET `/contactos/{id}` | sesión | — | 200 detalle. 404 "Contacto no encontrado", también si el id no es numérico | RF-16 |
| GET `/contactos/{id}/editar` | sesión | — | 200 formulario con `version` | RF-17 |
| POST `/contactos/{id}` | sesión | multipart `ContactoForm`, `version`, `accionFoto` = MANTENER, REEMPLAZAR o QUITAR | 302 al detalle con "Contacto actualizado". 200 con errores. 200 con el aviso de modificación simultánea. 404 si ya no existe | RF-17 |
| GET `/contactos/{id}/eliminar` | sesión | — | 200 página de confirmación | RF-18 |
| POST `/contactos/{id}/eliminar` | sesión | — | 302 a `/contactos` con "Contacto eliminado". 404 si no existe | RF-18 |
| GET `/contactos/{id}/foto` | sesión | — | 200 `image/jpeg` o `image/png` leída de `foto_contacto`, con `Cache-Control: private, no-store` y `X-Content-Type-Options: nosniff`. 404 si no tiene foto; entonces la vista muestra el avatar | RF-05, RF-14 |
| GET `/usuarios` | ADMIN | — | 200 lista. 403 si es USUARIO | RF-05, RF-08 |
| GET y POST `/usuarios/nuevo` | ADMIN | `UsuarioForm` | 302 a `/usuarios` con "Usuario creado". 200 con errores | RF-07 |
| POST `/usuarios/{id}/desactivar` y `/reactivar` | ADMIN | — | 302 a `/usuarios`. Mensaje de error si es el último ADMIN activo | RF-08 |
| Cualquier otra ruta sin sesión | — | — | 302 a `/login` | RF-05 |
| Subida que supera el límite del servidor | — | — | 200 con el formulario vacío y "Supera 2 MB" | RF-14 |

**Códigos de salida del arranque** [RF-06]:
| Código | Situación |
|---|---|
| `0` | Arranque normal. |
| `≠ 0` | No hay ningún ADMIN y faltan `ADMIN_*` o su contraseña incumple RF-07. Se muestra un mensaje en español que no incluye la contraseña. |
| `≠ 0` | El esquema no coincide con las entidades (`ddl-auto=validate`). |

## 4. Diseño por requisito
- **RF-01:**
  - Formulario de login de Spring Security con `usernameParameter=username`.
  - `UsuarioDetailsService` pasa el correo a minúsculas.
  - Las cuentas desactivadas y las credenciales incorrectas dan el mismo mensaje genérico.
  - `DaoAuthenticationProvider` ya compara la contraseña también cuando el usuario no existe, para que el tiempo de respuesta no lo revele.
  - Al iniciar sesión se cambia el ID de sesión, para evitar la fijación de sesión.
  - Siempre se redirige a `/contactos`, no a la página que se intentaba abrir.
- **RF-02:**
  - `isAccountNonLocked()` es verdadero cuando `bloqueado_hasta` es nulo o ya pasó; si no, se lanza `LockedException`.
  - Un listener de `AuthenticationFailureBadCredentialsEvent` suma 1 con un `UPDATE` atómico. Al llegar a 5 pone `bloqueado_hasta = now()+15 min` y el contador a 0.
  - Un listener de `AuthenticationSuccessEvent` reinicia el contador.
  - El intento durante el bloqueo lanza `LockedException`, no un error de credenciales, así que no cuenta.
- **RF-03:**
  - Spring Session JDBC con `spring.session.timeout=7d`. El vencimiento se cuenta desde el último uso.
  - La cookie es persistente, con `Max-Age=7d`.
  - Spring Session no vuelve a enviar la cookie si el ID no cambia, así que un filtro (`RenovacionDeSesionFilter`) la reenvía en cada respuesta autenticada. La cookie se define en `SesionConfig`. Así el navegador también renueva los 7 días.
  - Como las sesiones están en PostgreSQL, sobreviven al reinicio del servidor.
- **RF-04:** logout por `POST` con CSRF, `invalidateHttpSession`, borrado de la sesión en la base y `deleteCookies`. Spring Security ya envía cabeceras `Cache-Control: no-store`, así que "Atrás" no muestra datos tras salir.
- **RF-05:**
  - Las reglas de acceso son, en orden:
    1. `/login` y `/css/**`: públicas.
    2. `/usuarios/**`: solo `ADMIN`.
    3. Cualquier otra ruta: requiere sesión.
  - Las peticiones internas de error también se permiten (`DispatcherType.ERROR`).
  - Página 403 en español.
  - CSRF activo, con el token que Thymeleaf añade a los formularios.
- **RF-06:** `AdministradorInicial`, que se ejecuta al arrancar, comprueba si existe algún ADMIN. Si no existe, valida las variables `ADMIN_*` con `PoliticaContrasena` y lo crea. Si faltan o no son válidas, detiene el arranque.
- **RF-07:**
  - `UsuarioService.crear` hace todo esto:
    - valida con `PoliticaContrasena`;
    - pasa el correo a minúsculas;
    - cifra con `BCryptPasswordEncoder(12)`.
  - Si la base rechaza un correo repetido, el error se convierte en "Ya existe un usuario con ese correo", aunque dos registros lleguen a la vez.
- **RF-08:**
  - `desactivar` se hace en una transacción: bloquea con `PESSIMISTIC_WRITE` las filas de ADMIN activos, cuenta cuántos hay y rechaza la operación si quedaría en 0.
  - Al desactivar, borra las sesiones del usuario con `FindByIndexNameSessionRepository.findByPrincipalName`.
  - `reactivar` también reinicia el contador de intentos y el bloqueo.
- **RF-09 a RF-13:**
  - `ContactoForm` usa Bean Validation para lo obligatorio, los largos y el formato del DNI y del correo. El correo exige un dominio con punto, hasta 64 caracteres antes de la `@` y hasta 254 en total.
  - `ContactoService` hace el resto:
    - normaliza con `NormalizadorTexto` y `NormalizadorTelefono`;
    - ignora las filas vacías;
    - aplica el máximo de 5 y los duplicados dentro del contacto;
    - comprueba que el DNI no esté usado por otro contacto, con aviso amable.
  - La restricción `UNIQUE` de la base es la garantía final ante registros simultáneos. Su error se convierte en "Ya existe un contacto con ese DNI".
  - Los errores vuelven al controlador como errores por campo, y se conservan los datos menos la foto.
  - Los nombres aceptan letras latinas (`\p{IsLatin}`), espacio, `'`, `’` y `-`, y deben tener al menos una letra.
- **RF-14:** la foto pasa por estos pasos:
  1. Se comprueba el peso: 0 bytes da "Archivo vacío", más de 2 097 152 da "Supera 2 MB". El límite de multipart es 5 MB y el de la petición 6 MB, para que los archivos algo más grandes lleguen al servicio y el formulario no pierda los datos.
  2. Se comprueban los primeros bytes: `FF D8 FF` es JPEG y `89 50 4E 47 0D 0A 1A 0A` es PNG. Cualquier otra cosa da "Formato no permitido".
  3. `ImageReader.getWidth/getHeight` lee solo la cabecera. Más de 4000 px da error.
  4. Se decodifica la imagen con un listener de avisos. Si hay una excepción o el aviso de "final prematuro", da "Imagen dañada".
  5. Se vuelve a guardar con `ImageIO.write` en el mismo formato, lo que elimina EXIF, GPS y lo que vaya después del final de la imagen.
  6. La imagen recodificada se guarda en `foto_contacto` dentro de la misma transacción que el contacto. Si algo falla, el rollback deshace las dos cosas. El nombre original del archivo no se usa ni se guarda.

  Además:
  - `server.tomcat.max-swallow-size=10MB`, para que Tomcat no corte la conexión en subidas grandes.
  - `MaxUploadSizeExceededException` muestra "Supera 2 MB".
  - El avatar genérico es `img/avatar.svg`.
- **RF-15:**
  - El término se limpia, se recorta a 50 caracteres y se normaliza.
  - Se escapan `\`, `%` y `_`.
  - Consulta: `texto_busqueda LIKE %t% ESCAPE '\'`, o `dni LIKE t%` si el término solo tiene dígitos.
  - Orden: `apellido_paterno, apellido_materno NULLS FIRST, primer_nombre, creado_en, id`, con la ordenación en español "es-x-icu", para ordenar bien la ñ y las tildes.
  - Páginas de 10. Una página no válida pasa a ser 0, y una fuera de rango, la última.
  - Se usa una proyección `ContactoResumen`, para no cargar teléfonos ni fotos en la lista. Incluye `tieneFoto`, calculado con `EXISTS`, para elegir entre la foto y el avatar sin cargar los bytes.
- **RF-16:** `RecursoNoEncontradoException` y `MethodArgumentTypeMismatchException` dan 404 con "Contacto no encontrado".
- **RF-17:**
  - `@Version` en Contacto, con la versión en un campo oculto del formulario. Si no coincide, `ObjectOptimisticLockingFailureException` muestra el aviso de la spec y conserva lo escrito.
  - Teléfonos y correos con `orphanRemoval`.
  - `accionFoto` decide si la foto se mantiene, se reemplaza (se actualiza la fila de `foto_contacto`) o se quita (se borra la fila), en la misma transacción que el contacto.
- **RF-18:**
  - `GET` muestra la confirmación y solo `POST` con CSRF elimina; nunca se elimina con `GET`.
  - El borrado en cascada de la base elimina teléfonos, correos y la foto.
  - Al eliminar el contacto se libera su DNI.

**Requisitos no funcionales:**
- **RNF-01:** la cookie es `HttpOnly` y `SameSite=Lax`, con `Secure=${COOKIE_SECURE}`, que vale `true` en producción.
- **RNF-02:**
  - `show-sql` desactivado, y nunca se registran los valores de las consultas.
  - `ManejadorErroresGlobal` solo registra la clase de la excepción y un identificador, porque el mensaje de `DataIntegrityViolationException` incluye el DNI.
- **RNF-05:** los mensajes están en español en las plantillas y en el servicio.
- **RNF-07:** índices y proyección de la lista.

## 5. Decisiones técnicas
| # | Decisión | Por qué | Alternativa descartada |
|---|---|---|---|
| 5.1 | Añadir `spring-boot-starter-thymeleaf`, el starter de Spring Session JDBC de Boot 4.2 (se confirmará el nombre exacto del artefacto al añadirlo) y `spring-boot-starter-validation`, sin cambiar versiones | Ya figuran en el stack de `AGENTS.md`, así que no son dependencias nuevas (art. 1) | `thymeleaf-extras-springsecurity`, que no está en el stack; el menú de ADMIN se resuelve con `ModeloComunAdvice` |
| 5.2 | `schema.sql` propio, `spring.sql.init.mode=always` y `ddl-auto=validate` | Permite declarar `UNIQUE`, `CHECK`, `ON DELETE CASCADE` y la ordenación (art. 5) sin dependencias nuevas | Flyway, que es una dependencia fuera del stack. `ddl-auto=update`, que no garantiza las restricciones y puede cambiar el esquema sin control |
| 5.3 | Sesión con Spring Session JDBC, 7 días desde el último uso y la cookie reenviada en cada respuesta | Es lo que pide `AGENTS.md`. La sesión se invalida en el servidor (RF-04) y se pueden cerrar las de un usuario (RF-08) | Remember-me de Spring Security, que tiene una validez fija desde el login, crea un segundo mecanismo de sesión y complica el cierre de sesiones de RF-08 |
| 5.4 | Columna `texto_busqueda`, sin tildes y en minúsculas, calculada en Java con `java.text.Normalizer` | Búsqueda sin tildes, sin extensiones de PostgreSQL y fácil de probar | La extensión `unaccent` o `pg_trgm`, que exigen permisos de superusuario al instalar. Con 10 000 filas, un `LIKE` ya cumple RNF-07 |
| 5.5 | Detectar el tipo de la foto por sus primeros bytes y procesarla con `javax.imageio` | Java ya lo trae. Lee las dimensiones sin decodificar la imagen y la recodificación elimina los metadatos | Apache Tika, que es una dependencia nueva. Confiar en `Content-Type` o en la extensión, que la spec prohíbe |
| 5.6 | Fotos en PostgreSQL, en la tabla `foto_contacto` como `bytea` | La foto y el contacto se guardan en la misma transacción, no quedan archivos huérfanos, hay un solo respaldo, no hace falta configuración extra y cumple el art. 5 | Disco con `FOTOS_DIR`. Aligera la base, pero exige limpiar archivos a mano cuando falla una transacción y hacer dos respaldos. Con un máximo de 2 MB por foto y unos 10 000 contactos, la base crece unos 3 GB, un tamaño manejable |
| 5.7 | Bloqueo optimista con `@Version` | Detecta la edición simultánea sin bloquear filas mientras alguien edita | Bloqueo pesimista o dejar que gane el último en guardar, que la spec rechaza |
| 5.8 | Bloqueo `PESSIMISTIC_WRITE` al desactivar un ADMIN | Evita que dos ADMIN se desactiven a la vez y dejen el sistema sin ADMIN | Contar sin bloquear, que tiene una carrera entre la lectura y la escritura |
| 5.9 | BCrypt con coste 12 | Unos 250 ms por login: aceptable y más resistente | El coste por defecto, 10. Argon2, que no es lo que pide la constitución |
| 5.10 | Teléfono guardado en forma nacional de 9 dígitos | Los tres formatos válidos tienen 9 dígitos, el `CHECK` es simple y los duplicados se detectan al comparar | E.164 con `51`, que es más largo y obliga a reconvertir para mostrarlo |
| 5.11 | Pruebas contra PostgreSQL real, con una base de pruebas definida en `DB_URL_CONTACTOS_TEST` | Comprueban las restricciones, la ordenación, `LIKE ESCAPE` y Spring Session reales | H2, que no se comporta igual que PostgreSQL y es una dependencia nueva. Testcontainers, que es una dependencia nueva y exige Docker |

## 6. Estrategia de pruebas
**Niveles:**
1. **Unitarias**, sin Spring, con JUnit, AssertJ y Mockito:
   - `PoliticaContrasena`, `NormalizadorTexto`, `NormalizadorTelefono` y la validación de correo;
   - las validaciones de `FotoService`;
   - `ContactoService` y `UsuarioService` con repositorios simulados.
2. **Repositorio** (`@DataJpaTest` con `replace = NONE`, contra la base de pruebas) para comprobar:
   - las restricciones `UNIQUE` y `CHECK`, incluidos el tipo y el tamaño de la foto;
   - el borrado en cascada de la foto;
   - que la lista no carga los bytes de la foto;
   - el borrado en cascada;
   - la búsqueda y el orden;
   - el escape de comodines;
   - la paginación.
3. **Web y seguridad** (`@SpringBootTest` y MockMvc con `spring-security-test`) para comprobar:
   - las rutas y los roles;
   - CSRF;
   - el login y el bloqueo;
   - el logout;
   - las sesiones en la base;
   - los códigos de estado del contrato.
4. **Concurrencia:** dos hilos con el mismo DNI y dos ADMIN que se desactivan a la vez.
5. **Manual:** está en la checklist del README:
   - cerrar el navegador;
   - reiniciar el servidor;
   - volver el día siguiente, simulado bajando el timeout.

**Datos de prueba:** siempre ficticios y generados en las propias pruebas. Las imágenes se crean en memoria con `ImageIO`, y la cabecera PNG de 20 000 × 20 000 se construye byte a byte. Nunca hay datos reales en el repositorio (art. 7).

**Rendimiento (RNF-07):** una prueba con la etiqueta `rendimiento` carga 10 000 contactos y mide la búsqueda. No se ejecuta por defecto y se lanza a mano.

**Matriz de pruebas** (cada fila tiene el caso válido ✔ y el de rechazo ✘):
| RF | ✔ válido | ✘ rechazo | Nivel |
|---|---|---|---|
| RF-01 | Login con correo en mayúsculas | Contraseña mala, correo inexistente o usuario inactivo: mismo mensaje | Web |
| RF-02 | El éxito reinicia el contador | 5 fallos bloquean. Con el bloqueo, falla aunque la contraseña sea correcta. Tras 15 min vuelve a entrar | Web y unitaria con reloj inyectado (`Clock`) |
| RF-03 | La sesión está en la base y su vencimiento se renueva con cada uso | La sesión vencida redirige al login | Web |
| RF-04 | El logout borra la sesión y la cookie | La cookie vieja redirige al login. Logout sin CSRF da 403 | Web |
| RF-05 | Con sesión se entra a `/contactos` y el ADMIN a `/usuarios` | Sin sesión, cualquier ruta y la foto redirigen. USUARIO en `/usuarios` da 403. Sin CSRF da 403 | Web |
| RF-06 | Sin ADMIN, se crea | Variables que faltan o contraseña débil detienen el arranque. Si ya hay ADMIN, no se duplica | Unitaria |
| RF-07 | Se crea con el hash BCrypt | Correo repetido sin importar mayúsculas. Cada caso de contraseña de la spec, incluido el de 81 bytes | Unitaria y repositorio |
| RF-08 | Desactivar borra las sesiones y reactivar permite entrar | Último ADMIN y la carrera entre dos ADMIN | Web y concurrencia |
| RF-09 | Crear con lo mínimo y con lo máximo (5 y 5) | Faltan obligatorios. 0 teléfonos o 0 correos. 6 teléfonos. Datos conservados | Unitaria y web |
| RF-10 | Tildes, ñ, ü, apóstrofe y espacios dobles se limpian | Dígitos, solo espacios, 51 caracteres | Unitaria |
| RF-11 | DNI `01234567` | 7 o 9 dígitos, letras. Duplicado al crear, al editar y a la vez | Unitaria, repositorio y concurrencia |
| RF-12 | Cada formato válido y su forma normalizada. El mismo número en dos contactos | Móvil que empieza en 8, fijo sin código. Duplicado en otro formato dentro del contacto | Unitaria y repositorio |
| RF-13 | Mayúsculas pasan a minúsculas. El mismo correo en dos contactos | Formato inválido, sin punto en el dominio, duplicado dentro del contacto | Unitaria |
| RF-14 | JPEG y PNG válidos, PNG de 2 097 152 bytes. Se eliminan los metadatos GPS. Un archivo imagen y ZIP queda solo como imagen | 0 bytes, 2 097 153 bytes, SVG, PDF, 20 000 px, JPEG cortado, subida enorme. Si falla el guardado del contacto no queda la foto (rollback) | Unitaria, repositorio y web |
| RF-15 | "perez" encuentra a "Pérez". Prefijo de DNI. Orden con ñ. Páginas de 10 | Sin resultados. `%` buscado como carácter normal. Página fuera de rango | Repositorio y web |
| RF-16 | Muestra el detalle | Id inexistente o no numérico da 404 | Web |
| RF-17 | Editar teléfonos, correos y foto. Se borra la foto anterior | Quitar todos los teléfonos. Versión desactualizada. Contacto ya eliminado | Unitaria y web |
| RF-18 | Confirmar elimina en cascada (también `foto_contacto`) y libera el DNI | `GET` no elimina. Sin CSRF da 403 | Web y repositorio |
| RNF-02 | — | Una prueba captura los logs al registrar un DNI duplicado y comprueba que no aparecen el DNI, el teléfono ni el correo | Web |

## 7. Orden de implementación (un commit por paso)
1. Dependencias del stack, `schema.sql`, `application.properties` y `.env.example`.
2. Usuario, `PoliticaContrasena` y `AdministradorInicial`, con sus pruebas.
3. Seguridad: login, bloqueo, logout, rutas y CSRF, con sus pruebas.
4. Spring Session JDBC y la renovación de la cookie, con sus pruebas.
5. Gestión de usuarios (ADMIN), con sus pruebas.
6. Contacto: entidades, normalizadores y servicio, con sus pruebas.
7. Contactos web: lista, búsqueda, detalle, crear, editar y eliminar, con sus pruebas.
8. Foto: validación, recodificación, persistencia en `foto_contacto` y servicio de la foto, con sus pruebas.
9. Errores globales, revisión de logs y README.

## 8. Riesgos conocidos
- **Orientación de la foto:** al recodificar se pierde la orientación EXIF, y la foto puede verse girada. El recorte o giro está fuera de alcance según la spec.
- **Crecimiento de la base por las fotos:** unos 3 GB en el peor caso realista. Se vigila con el tamaño de `foto_contacto`.
- **JPEG en CMYK:** `ImageIO` no los lee, así que se rechazan como "Imagen dañada".
- **Ordenación "es-x-icu":** requiere PostgreSQL compilado con ICU, que viene incluido en los instaladores oficiales. Se comprobará en el paso 1.
