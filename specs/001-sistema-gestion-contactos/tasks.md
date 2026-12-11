# Tareas 001 — Sistema de Gestión de Contactos (MVP)

Se basa en `spec.md` y `plan.md`. Las tareas están en orden de dependencia y cada una dura entre 20 y 30 minutos. Cada tarea incluye sus pruebas (caso válido y rechazo, art. 4 de la constitución) y termina en un commit propio.

## Fase 0 · Base del proyecto

- [x] **T-01 · Añadir al proyecto Thymeleaf, Spring Session JDBC y la validación** — Stack (plan 5.1)
  **Hecho cuando:** `.\mvnw.cmd compile` pasa y `pom.xml` solo tiene esas tres dependencias nuevas, sin cambiar ninguna versión.

- [x] **T-02 · Preparar las variables de entorno y la base de pruebas** — RNF-01, RNF-08
  **Hecho cuando:**
  - `.env.example` lista todas las variables del plan con valores ficticios;
  - `.env` sigue fuera de git;
  - `.\mvnw.cmd test` arranca el contexto contra la base de pruebas, no contra la de desarrollo.

- [x] **"T-03 · Crear en la base las tablas de usuarios y sesiones"** — RF-01–RF-08
  **Hecho cuando:**
  - Al arrancar con una base vacía aparecen las tablas `usuario`, `spring_session` y `spring_session_attributes`.
  - Si se intenta insertar a mano un correo con mayúsculas o un rol distinto de ADMIN o USUARIO, la base lo rechaza.
  - Al arrancar por segunda vez no hay errores.

- [x] **T-04 · Crear en la base las tablas de contactos, teléfonos, correos y fotos** — RF-09–RF-14, RF-18
  **Hecho cuando:**
  - Insertar a mano cualquiera de estos datos falla:
    - un DNI repetido;
    - un DNI de 7 dígitos;
    - un teléfono `812345678`;
    - una foto de tipo `image/gif`.
  - Borrar un contacto borra también sus teléfonos, correos y foto.
  - La ordenación en español `es-x-icu` está disponible.

- [x] **T-05 · Hacer que Hibernate solo valide el esquema y deje de mostrar SQL** — RNF-02, art. 5
  **Hecho cuando:**
  - Si una entidad no coincide con su tabla, la aplicación no arranca.
  - Los logs ya no muestran consultas SQL.

## Fase 1 · Acceso y usuarios

- [x] **T-06 · Validar la política de contraseñas** — RF-07
  **Hecho cuando:**
  - Los seis casos de contraseña de la spec dan el resultado esperado en pruebas unitarias: "abcdefgh", "abc1234", "clave2026", 64 caracteres, 65 caracteres y 40 "ñ" más un número.
  - Cada rechazo muestra su mensaje.

- [x] **T-07 · Crear el administrador inicial al arrancar** — RF-06
  **Hecho cuando:**
  - Con la base vacía y las variables `ADMIN_*`, se crea un ADMIN con la contraseña cifrada con BCrypt.
  - Si faltan las variables o la contraseña es débil, la aplicación no arranca, y el mensaje no muestra la contraseña.
  - Al reiniciar no se crea un segundo ADMIN.

- [x] **T-08 · Iniciar sesión con correo y contraseña** — RF-01
  **Hecho cuando:**
  - El ADMIN inicial entra escribiendo su correo en mayúsculas y llega a `/contactos`.
  - Con un correo que no existe, una contraseña incorrecta o un usuario inactivo se ve siempre "Correo o contraseña incorrectos".
  - Si ya hay sesión, `/login` lleva a `/contactos`.

- [x] **T-09 · Impedir el acceso sin sesión a cualquier ruta** — RF-05
  **Hecho cuando:**
  - Sin sesión, cualquier ruta redirige a `/login`.
  - `/css/app.css` carga sin sesión.
  - Un formulario enviado sin token CSRF recibe 403.

- [ ] **T-10 · Bloquear la cuenta tras 5 intentos fallidos** — RF-02
  **Hecho cuando:**
  - Tras 5 contraseñas incorrectas, el sexto intento, aunque use la contraseña correcta, muestra el aviso de bloqueo.
  - Pasados 15 minutos en el reloj de prueba, entra.
  - Un inicio de sesión correcto reinicia el contador.
  - Los intentos con un correo que no existe no bloquean a nadie.

- [x] **T-11 · Cerrar sesión** — RF-04
  **Hecho cuando:**
  - "Cerrar sesión" lleva al login y la sesión desaparece de `spring_session`.
  - Si se usa de nuevo la cookie vieja, redirige al login.
  - Tras salir, el botón "Atrás" del navegador no muestra datos.

- [x] **T-12 · Mantener la sesión al cerrar el navegador y al reiniciar el servidor** — RF-03, RNF-04
  **Hecho cuando:**
  - Tras iniciar sesión hay una fila en `spring_session` con 7 días de inactividad permitidos.
  - Si se reinicia el servidor y se recarga, la persona sigue dentro sin volver a iniciar sesión.

- [x] **T-13 · Renovar los 7 días de sesión con cada uso** — RF-03, RNF-01
  **Hecho cuando:**
  - Cada respuesta con la sesión iniciada reenvía la cookie con `Max-Age` de 7 días, `HttpOnly` y `SameSite=Lax`, y también `Secure` cuando `COOKIE_SECURE=true`.
  - Una sesión sin uso más allá del plazo, con un plazo reducido para la prueba, redirige al login.

- [ ] **T-14 · Ver la lista de usuarios (solo ADMIN)** — RF-05, RF-08
  **Hecho cuando:**
  - El ADMIN ve los usuarios con su rol y su estado.
  - Un USUARIO que abre `/usuarios` recibe una página 403 en español.
  - El enlace "Usuarios" del menú solo lo ve el ADMIN.

- [ ] **T-15 · Dar de alta un usuario desde la interfaz** — RF-07
  **Hecho cuando:**
  - El ADMIN crea un USUARIO y ese usuario puede iniciar sesión.
  - Si se repite un correo, aunque esté escrito con otras mayúsculas, aparece "Ya existe un usuario con ese correo".
  - Una contraseña que no cumple la política muestra la regla junto al campo.

- [ ] **T-16 · Desactivar y reactivar un usuario** — RF-08
  **Hecho cuando:**
  - Al desactivar a un usuario con sesión abierta, su siguiente petición lo lleva al login y ya no puede entrar.
  - Al reactivarlo, entra de nuevo.
  - Desactivar al último ADMIN activo muestra un error.

- [ ] **T-17 · Evitar que dos ADMIN se desactiven a la vez** — RF-08
  **Hecho cuando:** una prueba de concurrencia con dos hilos que se desactivan mutuamente siempre deja al menos un ADMIN activo.

## Fase 2 · Contactos

- [x] **T-18 · Limpiar y validar nombres y apellidos** — RF-10
  **Hecho cuando:**
  - "  José   María " se guarda como "José María".
  - Se aceptan tildes, ñ, ü, apóstrofe y guion.
  - Se rechazan los dígitos, un campo solo con espacios y un texto de 51 caracteres.

- [ ] **T-19 · Validar y normalizar teléfonos peruanos** — RF-12
  **Hecho cuando:**
  - Estas entradas se guardan así:

    | Se escribe | Se guarda |
    |---|---|
    | `+51 987 654 321` | `987654321` |
    | `(01) 456-7890` | `014567890` |
    | `+51 44 123456` | `044123456` |

  - Se rechazan un móvil que empieza en 8 y un fijo sin código de área.

- [ ] **T-20 · Validar correos de contacto** — RF-13
  **Hecho cuando:**
  - `Ana@Ejemplo.PE` se guarda en minúsculas.
  - Se rechazan un correo sin `@`, uno con un dominio sin punto y uno de más de 254 caracteres.

- [ ] **T-21 · Generar el texto de búsqueda sin tildes** — RF-15
  **Hecho cuando:** "María Quispe Ñahui" produce "maria quispe nahui", y la misma palabra escrita con la tilde unida a la letra o como carácter aparte da el mismo resultado.

- [ ] **T-22 · Aplicar las reglas de negocio al guardar un contacto** — RF-09, RF-11, RF-12, RF-13
  **Hecho cuando:**
  - Las pruebas rechazan, cada uno con el mensaje de la spec:
    - un contacto sin teléfonos o sin correos;
    - un sexto teléfono;
    - un teléfono repetido en otro formato dentro del mismo contacto;
    - un DNI ya usado.
  - Las pruebas aceptan el mismo teléfono en dos contactos distintos.

- [ ] **T-23 · Ver el detalle de un contacto** — RF-16
  **Hecho cuando:**
  - Muestra los nombres, el DNI, los teléfonos con formato y los correos, con un avatar genérico.
  - Un id inexistente o `abc` muestra "Contacto no encontrado" con 404, sin detalles técnicos.

- [ ] **T-24 · Registrar un contacto desde el formulario** — RF-09, RF-10–RF-13
  **Hecho cuando:**
  - Desde "Nuevo contacto" se registra un contacto con dos teléfonos y dos correos, y se llega a su detalle con "Contacto registrado".
  - Con un DNI de 7 dígitos, el error aparece junto al campo y el resto de lo escrito se conserva.

- [ ] **T-25 · Rechazar el mismo DNI registrado a la vez por dos personas** — RF-11, RNF-02
  **Hecho cuando:**
  - En una prueba de concurrencia solo se guarda uno de los dos contactos, y el otro recibe "Ya existe un contacto con ese DNI".
  - El log del error no contiene el DNI.

- [ ] **T-26 · Listar los contactos de 10 en 10** — RF-15
  **Hecho cuando:**
  - Con 25 contactos hay 3 páginas, ordenadas por apellido paterno, apellido materno y primer nombre.
  - "Ñ" va después de "N", y a igual nombre se ordena por fecha de alta.
  - `?pagina=99` muestra la última página y `?pagina=abc` muestra la primera.

- [ ] **T-27 · Buscar contactos por DNI, nombre o apellido** — RF-15, RNF-07
  **Hecho cuando:**
  - "perez" encuentra a "Pérez", y "0123" encuentra el DNI `01234567`.
  - "%" no devuelve todos los contactos.
  - Un término sin coincidencias muestra "No se encontraron contactos", y un término vacío muestra la lista completa.

- [ ] **T-28 · Editar un contacto** — RF-17, RF-11
  **Hecho cuando:**
  - Se cambia un teléfono, se añade un correo y se quita otro, y el detalle muestra "Contacto actualizado" con los cambios.
  - Quitar todos los teléfonos se rechaza.
  - Poner el DNI de otro contacto se rechaza.

- [ ] **T-29 · Avisar si otra persona modificó el contacto antes de guardar** — RF-17
  **Hecho cuando:**
  - Con el mismo contacto abierto en dos pestañas, la segunda en guardar ve "El contacto fue modificado por otra persona…" y conserva lo que escribió.
  - Editar un contacto que ya fue eliminado muestra "Contacto no encontrado".

- [ ] **T-30 · Eliminar un contacto con confirmación** — RF-18
  **Hecho cuando:**
  - "Eliminar" abre la página de confirmación.
  - Al confirmar, vuelve a la lista con "Contacto eliminado", y sus teléfonos y correos ya no están en la base.
  - Su DNI se puede registrar de nuevo.
  - Abrir la ruta de eliminar con `GET` no borra nada.

## Fase 3 · Foto del contacto

- [ ] **T-31 · Reconocer JPEG y PNG por su contenido real y su peso** — RF-14
  **Hecho cuando:**
  - Un `.jpg` que en realidad es un PDF y un SVG renombrado como `.png` dan "Formato no permitido".
  - 0 bytes da "Archivo vacío".
  - 2 097 152 bytes se acepta y 2 097 153 da "Supera 2 MB".

- [ ] **T-32 · Rechazar imágenes demasiado grandes o dañadas** — RF-14
  **Hecho cuando:**
  - Un PNG cuya cabecera dice 20 000 × 20 000 px se rechaza con "Supera 4000 × 4000 px" sin decodificarlo, y la prueba no consume memoria apreciable.
  - Un JPEG cortado da "Imagen dañada".

- [ ] **T-33 · Recodificar la foto para quitar metadatos y contenido extra** — RF-14
  **Hecho cuando:**
  - Un JPEG con ubicación GPS se guarda sin EXIF.
  - Una imagen con un ZIP pegado al final se guarda solo como imagen: ya no aparece la firma `PK`.

- [ ] **T-34 · Adjuntar una foto al registrar un contacto** — RF-14, RF-09
  **Hecho cuando:**
  - Registrar un contacto con foto guarda una fila en `foto_contacto`, sin el nombre original del archivo.
  - Si el contacto no se guarda (por ejemplo, por un DNI duplicado), tampoco queda la foto.
  - Una foto inválida muestra su motivo junto al campo y el resto de lo escrito se conserva.

- [ ] **T-35 · Mostrar la foto solo a usuarios con sesión** — RF-05, RF-14
  **Hecho cuando:**
  - La lista y el detalle muestran la foto o el avatar genérico.
  - `/contactos/{id}/foto` sin sesión redirige al login.
  - Con sesión responde la imagen con `Cache-Control: private, no-store` y `nosniff`.
  - Un contacto sin foto da 404.

- [ ] **T-36 · Mantener, reemplazar o quitar la foto al editar** — RF-17, RF-18
  **Hecho cuando:**
  - Las tres opciones funcionan, y tras reemplazar o quitar no queda la foto anterior en la base.
  - Al eliminar un contacto con foto, su fila de `foto_contacto` desaparece.

- [ ] **T-37 · Mostrar "Supera 2 MB" cuando la subida es demasiado grande** — RF-14
  **Hecho cuando:**
  - Subir un archivo de 8 MB muestra el formulario con "Supera 2 MB", no una página de error.
  - Uno de 3 MB llega a la validación y conserva lo escrito.

## Fase 4 · Cierre

- [ ] **T-38 · Comprobar que los logs no contienen datos personales** — RNF-02
  **Hecho cuando:** una prueba captura los logs al registrar un DNI duplicado y un teléfono inválido, y no aparecen el DNI, el teléfono ni el correo.

- [ ] **T-39 · Medir la búsqueda con 10 000 contactos** — RNF-07
  **Hecho cuando:**
  - La prueba con la etiqueta `rendimiento` carga 10 000 contactos ficticios y la búsqueda responde en menos de 1 segundo.
  - Esa prueba no se ejecuta con `.\mvnw.cmd test` por defecto.

- [ ] **T-40 · Escribir el README** — Criterios de finalización
  **Hecho cuando:**
  - Siguiendo el README desde cero se crea la base, se arranca la aplicación y se entra con el administrador inicial.
  - Incluye las reglas de negocio, las decisiones principales, cómo se trabajó con la IA y la lista de comprobaciones manuales.

- [ ] **T-41 · Comprobar a mano la sesión persistente** — RF-03, RF-04
  **Hecho cuando:** la lista de comprobaciones del README está completa:
  - la sesión sigue tras cerrar el navegador;
  - la sesión sigue tras reiniciar el servidor;
  - tras el plazo de inactividad, simulado, pide iniciar sesión;
  - "Cerrar sesión" la invalida.

- [ ] **T-42 · Verificación final** — RF-01–RF-18
  **Hecho cuando:**
  - `.\mvnw.cmd test` pasa en verde.
  - Cada fila de la matriz de pruebas de `plan.md` tiene su prueba del caso válido y del rechazo.
  - `git status` no muestra `.env`, `target/` ni otros archivos generados.

