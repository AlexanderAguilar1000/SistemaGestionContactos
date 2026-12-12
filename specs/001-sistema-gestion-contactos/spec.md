# Spec 001 — Sistema de Gestión de Contactos (MVP)

## 1. Contexto y objetivo
Una pequeña empresa guarda los datos de sus clientes y proveedores en hojas de cálculo. Esto provoca pérdida de datos, contactos duplicados y que cualquiera pueda ver toda la información.

**Objetivo:** un sistema web sencillo donde solo las personas autorizadas por la empresa gestionen los contactos. El sistema debe garantizar:
- que no haya contactos duplicados (DNI único);
- que los datos sean válidos (validados en el servidor);
- que la información persista;
- que la sesión siga abierta entre visitas hasta que la persona cierre sesión.

## 2. Usuarios
- **Administrador (ADMIN):** persona responsable del sistema. Crea y desactiva las cuentas de los usuarios y también gestiona contactos.
- **Usuario (USUARIO):** empleado autorizado. Gestiona todos los contactos de la empresa.
- **Visitante no autenticado:** solo puede ver la pantalla de inicio de sesión.

## 3. Historias de usuario
- HU-01: Como usuario registrado, quiero iniciar sesión con mi correo y contraseña para acceder al sistema.
- HU-02: Como usuario, quiero que mi sesión siga abierta al recargar la página o volver otro día, para no tener que ingresar a cada rato.
- HU-03: Como usuario, quiero cerrar sesión para que nadie más use mi cuenta en ese equipo.
- HU-04: Como empresa, quiero que nadie sin sesión pueda ver ni modificar datos.
- HU-05: Como administrador, quiero crear usuarios y desactivarlos para controlar quién accede.
- HU-06: Como usuario, quiero registrar un contacto con sus nombres, apellidos, DNI, teléfonos, correos y foto.
- HU-07: Como usuario, quiero listar y buscar contactos por DNI, nombre o apellido para encontrarlos rápido.
- HU-08: Como usuario, quiero ver el detalle de un contacto.
- HU-09: Como usuario, quiero editar un contacto para mantener sus datos al día.
- HU-10: Como usuario, quiero eliminar un contacto, confirmándolo antes, para no borrarlo por error.

## 4. Requisitos funcionales (criterios en notación EARS)

### Autenticación y sesión

**RF-01 Inicio de sesión**
- Cuando una persona envíe un correo y una contraseña que correspondan a un usuario activo y no bloqueado, el sistema deberá iniciar su sesión y llevarla a la lista de contactos.
- Si el correo no existe, la contraseña es incorrecta o el usuario está desactivado, entonces el sistema deberá mostrar el mensaje genérico "Correo o contraseña incorrectos", sin revelar cuál dato falló.
- El sistema deberá comparar el correo sin distinguir mayúsculas de minúsculas.

**RF-02 Bloqueo por intentos fallidos**
- Cuando un usuario acumule 5 intentos fallidos seguidos, el sistema deberá bloquear su cuenta durante 15 minutos.
- Mientras la cuenta esté bloqueada, el sistema deberá rechazar el inicio de sesión aunque la contraseña sea correcta, y mostrar un mensaje que indique que se intente más tarde.
- Cuando el usuario inicie sesión correctamente, el sistema deberá reiniciar su contador de intentos fallidos.
- Cuando el sistema bloquee una cuenta, deberá poner su contador de intentos a 0. Los intentos durante el bloqueo no cuentan ni alargan el bloqueo.
- Los intentos con un correo que no existe no bloquean ninguna cuenta.

**RF-03 Sesión persistente**
- Mientras la persona no haya cerrado sesión y no hayan pasado 7 días desde su última actividad, el sistema deberá mantenerla autenticada aunque recargue la página, cierre el navegador o se reinicie el servidor.
- Cuando la persona use el sistema (cualquier petición hecha con la sesión iniciada), el sistema deberá renovar el plazo de 7 días a partir de ese momento.
- Cuando pasen 7 días sin actividad, el sistema deberá pedir que vuelva a iniciar sesión.

**RF-04 Cierre de sesión**
- Cuando la persona elija "Cerrar sesión", el sistema deberá invalidar su sesión en el servidor, eliminar la cookie y llevarla a la pantalla de inicio de sesión.
- Si alguien vuelve a usar una sesión cerrada, entonces el sistema deberá tratarlo como no autenticado.

**RF-05 Protección de rutas**
- Si una persona no autenticada intenta acceder a cualquier página, acción o foto que no sea el inicio de sesión o las hojas de estilo que este necesita, entonces el sistema deberá redirigirla al inicio de sesión.
- Si un USUARIO intenta acceder a la gestión de usuarios, entonces el sistema deberá denegarle el acceso.
- El sistema deberá rechazar los formularios que no incluyan un token anti-CSRF válido.

### Usuarios

**RF-06 Sin auto-registro**
- El sistema no deberá ofrecer ninguna forma pública de crear cuentas.
- Cuando el sistema arranque sin ningún ADMIN, deberá crear el administrador inicial con los datos definidos en la configuración del entorno.

**RF-07 Crear usuario (solo ADMIN)**
- Cuando un ADMIN registre un usuario con nombre, correo, contraseña inicial y rol, el sistema deberá guardarlo activo, con la contraseña cifrada con BCrypt.
- Si el correo ya pertenece a otro usuario (sin distinguir mayúsculas de minúsculas), entonces el sistema deberá rechazar el registro con el mensaje "Ya existe un usuario con ese correo".
- Si la contraseña tiene menos de 8 o más de 64 caracteres, o no contiene al menos una letra y un número, entonces el sistema deberá rechazarla con un mensaje que explique la regla.
- Si la contraseña ocupa más de 72 bytes en UTF-8, entonces el sistema deberá rechazarla con el mensaje "La contraseña es demasiado larga". El sistema nunca deberá recortar una contraseña sin avisar. (BCrypt solo usa los primeros 72 bytes, y una letra con tilde o una ñ ocupa 2 bytes.)

**RF-08 Desactivar y reactivar usuario (solo ADMIN)**
- Cuando un ADMIN desactive un usuario, el sistema deberá impedirle iniciar sesión e invalidar sus sesiones abiertas.
- Si la desactivación dejaría al sistema sin ningún ADMIN activo, entonces el sistema deberá rechazarla.
- Cuando un ADMIN reactive un usuario, el sistema deberá permitirle iniciar sesión de nuevo.

### Contactos

**RF-09 Crear contacto**
- Cuando un usuario autenticado envíe un contacto válido, el sistema deberá guardarlo y mostrar su detalle con el mensaje "Contacto registrado".
- El sistema deberá exigir el primer nombre, el apellido paterno, el DNI, al menos un teléfono y al menos un correo.
- Si el contacto tiene más de 5 teléfonos o más de 5 correos, entonces el sistema deberá rechazarlo con el mensaje "Máximo 5 teléfonos" o "Máximo 5 correos".
- El segundo nombre, el apellido materno y la foto son opcionales.
- Si algún dato no es válido, entonces el sistema deberá rechazar el registro, mostrar el error junto a cada campo y conservar los datos ya ingresados (salvo la foto).

**RF-10 Validación de nombres y apellidos**
- El sistema deberá aceptar letras (incluidas tildes, ñ y ü), espacios, apóstrofes y guiones, con un máximo de 50 caracteres por campo.
- El sistema deberá quitar los espacios al inicio y al final, y reducir los espacios repetidos a uno solo.
- Si un campo obligatorio queda vacío después de limpiarlo, entonces el sistema deberá rechazarlo.

**RF-11 Validación y unicidad del DNI**
- El sistema deberá aceptar solo DNI de exactamente 8 dígitos numéricos.
- Si el DNI ya pertenece a otro contacto, entonces el sistema deberá rechazar el registro o la edición con el mensaje "Ya existe un contacto con ese DNI".
- La unicidad del DNI también deberá estar garantizada por la base de datos, aunque se intente registrar el mismo DNI al mismo tiempo.

**RF-12 Validación de teléfonos**
- El sistema deberá aceptar un teléfono móvil: 9 dígitos que empiezan en 9.
- El sistema deberá aceptar un teléfono fijo: código de área seguido del número. Para Lima, 01 más 7 dígitos; para provincias, 0 más dos dígitos del código de área y luego 6 dígitos.
- El sistema deberá aceptar, opcionalmente, el prefijo +51 o 51 sin el 0 del código de área, y aceptar espacios o guiones al ingresar el número.
- El sistema deberá guardar cada teléfono solo con sus dígitos, en una forma normalizada.
- Si un mismo contacto tiene dos teléfonos iguales una vez normalizados, entonces el sistema deberá rechazarlos.
- Un mismo teléfono puede pertenecer a contactos distintos (por ejemplo, la central de una empresa).

**RF-13 Validación de correos**
- El sistema deberá aceptar solo correos con formato válido de hasta 254 caracteres y guardarlos en minúsculas.
- Si un mismo contacto tiene dos correos iguales, entonces el sistema deberá rechazarlos.
- Un mismo correo puede pertenecer a contactos distintos.

**RF-14 Foto del contacto**
- Cuando se adjunte una foto, el sistema deberá aceptarla solo si se cumplen todas estas condiciones:
  - su contenido real es JPEG o PNG, sin fiarse de la extensión ni del tipo que declara el navegador;
  - pesa entre 1 byte y 2 MB (2 097 152 bytes);
  - mide como máximo 4000 × 4000 píxeles.
- El sistema deberá comprobar las dimensiones antes de decodificar la imagen completa.
- Si la foto no cumple alguna condición, entonces el sistema deberá rechazar la operación indicando el motivo ("Formato no permitido", "Archivo vacío", "Supera 2 MB", "Supera 4000 × 4000 px" o "Imagen dañada"), y no guardar ningún archivo.
- Si la petición supera el tamaño máximo que admite el servidor, entonces el sistema deberá mostrar "Supera 2 MB" en el formulario, no una página de error técnica.
- Cuando acepte una foto, el sistema deberá decodificarla y volver a guardarla en el mismo formato. Con eso se eliminan los metadatos (incluida la ubicación GPS) y cualquier contenido ajeno a la imagen.
- El sistema no deberá usar ni guardar el nombre original del archivo.
- Si falla el guardado del contacto, entonces el sistema no deberá guardar la foto, y al revés: el contacto y su foto se guardan juntos o no se guarda ninguno.
- El sistema deberá mostrar las fotos solo a usuarios autenticados.
- Mientras un contacto no tenga foto, el sistema deberá mostrar un avatar genérico.

**RF-15 Listar y buscar**
- El sistema deberá listar los contactos ordenados por apellido paterno, apellido materno y primer nombre, de 10 en 10 por página.
- En la lista, el sistema deberá mostrar el DNI completo, porque solo la ven usuarios autorizados y la búsqueda se hace por DNI.
- Cuando el usuario escriba un término de búsqueda, el sistema deberá mostrar los contactos cuyo DNI empiece por ese término o cuyos nombres o apellidos lo contengan.
- La búsqueda no deberá distinguir mayúsculas de minúsculas ni tildes.
- Si no hay resultados, entonces el sistema deberá mostrar "No se encontraron contactos".
- Si el término está vacío, el sistema deberá mostrar la lista completa. El término se limpia de espacios, se limita a 50 caracteres, y `%` y `_` se buscan como caracteres normales.
- A igualdad de nombres y apellidos, el sistema deberá ordenar por fecha de alta.
- Si se pide una página que no existe, entonces el sistema deberá mostrar la última página.

**RF-16 Ver detalle**
- Cuando el usuario abra un contacto, el sistema deberá mostrar todos sus datos y su foto.
- Si el contacto no existe, entonces el sistema deberá mostrar el mensaje "Contacto no encontrado", sin detalles técnicos.

**RF-17 Editar contacto**
- Cuando el usuario guarde cambios válidos, el sistema deberá actualizar el contacto, incluidos sus teléfonos y correos (agregar, modificar o quitar), aplicando las mismas reglas de RF-09 a RF-14.
- Al editar, la persona deberá poder elegir entre mantener, reemplazar o quitar la foto.
- Cuando se reemplace o se quite la foto, el sistema deberá eliminar la foto anterior.
- Si otra persona guardó cambios en el contacto después de que se abrió el formulario, entonces el sistema deberá rechazar la edición con el mensaje "El contacto fue modificado por otra persona. Vuelve a abrirlo para ver los cambios." y conservar en pantalla lo que se había escrito.

**RF-18 Eliminar contacto**
- Cuando el usuario pida eliminar un contacto, el sistema deberá pedir una confirmación explícita.
- Cuando el usuario confirme, el sistema deberá eliminar definitivamente el contacto, sus teléfonos, sus correos y su foto.
- El DNI eliminado deberá quedar libre para registrarlo de nuevo.

## 5. Requisitos no funcionales
- **RNF-01 Seguridad:**
  - Contraseñas solo con BCrypt, nunca en texto plano ni en logs.
  - Cookie de sesión `HttpOnly` y `SameSite`, y `Secure` en producción.
  - CSRF activo.
  - Claves fuera del repositorio.
- **RNF-02 Privacidad:** no registrar en logs el DNI, los teléfonos ni los correos.
- **RNF-03 Integridad:**
  - Toda validación ocurre en el servidor; la validación en pantalla es solo un apoyo.
  - La unicidad del DNI y del correo de usuario también se garantiza en la base de datos.
- **RNF-04 Persistencia:** usuarios, contactos y sesiones sobreviven a un reinicio del servidor.
- **RNF-05 Idioma:** pantallas y mensajes en español.
- **RNF-06 Usabilidad:** interfaz sencilla y usable desde un navegador de escritorio actual.
- **RNF-07 Rendimiento:** la lista y la búsqueda responden en menos de 1 segundo con hasta 10 000 contactos.
- **RNF-08 Pruebas:** cada regla de negocio y de acceso tiene una prueba del caso válido y otra del rechazo.

## 6. Casos límite
- Dos usuarios registran a la vez el mismo DNI: solo se guarda uno y el otro recibe el error de DNI duplicado.
- DNI con letras, de 7 o de 9 dígitos, o con espacios: se rechaza. Un DNI que empieza en 0 (por ejemplo, `01234567`) es válido.
- Teléfono `+51 987 654 321`: válido, se normaliza.
- `912345678` repetido en el mismo contacto con otro formato (por ejemplo, `+51912345678`): se rechaza por duplicado.
- Teléfono móvil que empieza con 8, o fijo sin código de área: se rechaza.
- Correo con mayúsculas: se guarda en minúsculas. `A@x.com` y `a@x.com` en el mismo contacto cuentan como duplicado.
- Archivo `.jpg` que en realidad es un PDF o un ejecutable: se rechaza.
- PNG de 2 097 152 bytes: se acepta. De 2 097 153 bytes: se rechaza.
- Archivo de 0 bytes: se rechaza ("Archivo vacío").
- SVG renombrado como `.png`: se rechaza.
- PNG de 300 KB que mide 20 000 × 20 000 px: se rechaza sin decodificarlo.
- JPEG con cabecera válida pero cortado: se rechaza ("Imagen dañada").
- JPEG con ubicación GPS: se guarda sin metadatos.
- Archivo que es imagen y también ZIP: se guarda solo la imagen recodificada.
- Editar quitando todos los teléfonos o todos los correos: se rechaza.
- Contacto con un sexto teléfono: se rechaza ("Máximo 5 teléfonos").
- El mismo teléfono `987654321` en dos contactos distintos: se acepta.
- Dos personas abren el mismo contacto y guardan: la segunda recibe el aviso de modificación y no pierde lo escrito.
- Editar un contacto que otro usuario acaba de eliminar: se muestra "Contacto no encontrado".
- Desactivar a un usuario con sesión abierta: en su siguiente petición se le pide iniciar sesión.
- El único ADMIN activo intenta desactivarse a sí mismo: se rechaza.
- 6.º intento de login dentro del bloqueo, aunque la contraseña sea correcta: se rechaza.
- Acceso directo a la URL de una foto sin sesión: se redirige al login.
- Búsqueda con "perez": encuentra a "Pérez".
- Contraseña "abcdefgh" (sin números): se rechaza.
- Contraseña "abc1234" (7 caracteres): se rechaza.
- Contraseña "clave2026": se acepta.
- Contraseña de 64 caracteres ASCII con letras y números: se acepta. De 65 caracteres: se rechaza.
- Contraseña de 40 "ñ" más un número (41 caracteres, 81 bytes): se rechaza como demasiado larga.
- Usuario que usa el sistema el día 6 de su sesión: el plazo se renueva por 7 días más.

## 7. Fuera de alcance (MVP)
- Auto-registro, recuperación de contraseña por correo y verificación en dos pasos.
- Documentos que no sean DNI (carné de extranjería, RUC, pasaporte) y contactos que sean empresas.
- Clasificación de contactos como cliente o proveedor. (Ya no está fuera de alcance: la cubre la spec 002.)
- Eliminación lógica, papelera e historial de cambios o auditoría.
- Importar o exportar (Excel, CSV) y migrar las hojas de cálculo actuales.
- Contactos privados por usuario: todos los usuarios ven todos los contactos.
- Edición de usuarios (nombre, rol), cambio de contraseña por el propio usuario y restablecimiento por el ADMIN. Consecuencia aceptada: si un usuario olvida su contraseña, el ADMIN lo desactiva y lo da de alta con otro correo.
- Recorte o redimensionado de fotos.
- API pública y aplicación móvil.

## 8. Criterios de finalización
- Todos los RF-01 a RF-18 están implementados, y sus criterios EARS tienen pruebas automáticas del caso válido y del rechazo.
- Las pruebas pasan al ejecutarlas.
- Se puede comprobar a mano que la sesión sigue abierta tras cerrar el navegador y tras reiniciar el servidor, y que al cerrar sesión deja de funcionar.
- Ninguna página ni foto es accesible sin sesión, y la gestión de usuarios no es accesible para un USUARIO.
- No hay claves ni datos personales reales en el repositorio, y las variables nuevas están en el archivo de ejemplo del entorno.
- El README documenta cómo crear la base de datos y el administrador inicial, así como las reglas de negocio de esta spec.

## 9. Dudas abiertas
Sin dudas abiertas.
