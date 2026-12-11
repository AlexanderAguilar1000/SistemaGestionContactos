# Maqueta: Sistema de Gestión de Contactos

## 1. Qué quiero que hagas
Crea una **maqueta navegable** de una aplicación web interna con la que una pequeña empresa gestiona los contactos de sus clientes y proveedores. Solo entran personas autorizadas por la empresa.

- Es solo diseño visual: **sin backend, sin base de datos y sin autenticación real**. Usa los datos ficticios de la sección 7.
- **Todos los textos en español.**
- Pensada para **navegador de escritorio**. No hace falta diseño móvil.
- Interfaz **sencilla y sobria**, de herramienta de trabajo.
- La aplicación final se construirá con **páginas renderizadas en el servidor (Thymeleaf) y CSS propio**. Por eso: HTML semántico, formularios normales, páginas completas en lugar de modales o paneles deslizantes, y la menor cantidad posible de JavaScript.
- **No añadas pantallas ni funciones que no estén en este documento** (ver sección 8).

## 2. Estilo visual
- Tema claro, fondo blanco o gris muy suave, texto casi negro (`#1f2328`).
- Un solo color principal (azul sobrio) para botones y enlaces.
- Rojo (`#b00020`) para errores y para la acción de eliminar. Verde para mensajes de éxito.
- Tipografía del sistema (`system-ui, sans-serif`).
- Fotos de contacto circulares. Si no hay foto, un avatar genérico de silueta.
- Accesible: etiquetas visibles en cada campo, buen contraste y foco visible. Los errores no se indican solo con color.

## 3. Roles y navegación
| Rol | Qué puede ver |
|---|---|
| Visitante sin sesión | Solo la pantalla de inicio de sesión |
| USUARIO | Contactos |
| ADMIN | Contactos y gestión de usuarios |

Cabecera de todas las páginas con sesión:
- Nombre del sistema a la izquierda.
- Enlace **Contactos**.
- Enlace **Usuarios**, solo si es ADMIN.
- Botón **Cerrar sesión** a la derecha.

La pantalla de inicio de sesión no lleva cabecera.

## 4. Pantallas

### 4.1 Iniciar sesión (`/login`)
- Tarjeta centrada con el título "Iniciar sesión".
- Campos **Correo** y **Contraseña**, y botón **Entrar**.
- **No hay** "Registrarse", "Olvidé mi contraseña" ni "Recordarme".
- Estados:
  - Credenciales incorrectas: "Correo o contraseña incorrectos".
  - Cuenta bloqueada: "Cuenta bloqueada temporalmente. Inténtalo más tarde."
- Al entrar se va a la lista de contactos.

### 4.2 Lista de contactos (`/contactos`)
- Título "Contactos" y botón **Nuevo contacto**.
- Buscador con el texto de ayuda "Buscar por DNI, nombre o apellido" (máximo 50 caracteres) y botón **Buscar**. La búsqueda no distingue mayúsculas ni tildes: "perez" encuentra a "Pérez".
- Tabla con: **foto** (miniatura o avatar), **apellidos**, **nombres**, **DNI** (completo) y acciones **Ver**, **Editar** y **Eliminar**.
- La tabla **no** muestra teléfonos ni correos.
- Orden: apellido paterno, apellido materno y primer nombre.
- Paginación de **10 en 10**.
- Estados:
  - Sin resultados: "No se encontraron contactos".
  - Tras eliminar: mensaje de éxito "Contacto eliminado".

### 4.3 Formulario de contacto (crear: `/contactos/nuevo`, editar: `/contactos/{id}/editar`)
Título "Nuevo contacto" o "Editar contacto". El mismo formulario sirve para ambos.

| Campo | Obligatorio | Regla (mostrar como ayuda si es útil) |
|---|---|---|
| Primer nombre | Sí | Letras, espacios, apóstrofes y guiones. Máximo 50 |
| Segundo nombre | No | Igual |
| Apellido paterno | Sí | Igual |
| Apellido materno | No | Igual |
| DNI | Sí | Exactamente 8 dígitos. Puede empezar en 0. No se repite entre contactos |
| Teléfonos | Al menos 1 | De 1 a 5, sin repetir en el mismo contacto. Móvil de 9 dígitos que empieza en 9, o fijo con código de área. Se puede escribir con `+51`, espacios, guiones o paréntesis |
| Correos | Al menos 1 | De 1 a 5, sin repetir en el mismo contacto. Hasta 254 caracteres cada uno. Se guardan en minúsculas |
| Foto | No | JPG o PNG, hasta 2 MB y 4000 × 4000 px |

- Teléfonos y correos son **listas de filas**, con botones **Agregar teléfono** / **Agregar correo** y **Quitar** en cada fila. El botón de agregar se desactiva al llegar a 5.
- Foto al **crear**: selector de archivo.
- Foto al **editar**: vista previa de la foto actual y tres opciones: **Mantener** (por defecto), **Reemplazar** (muestra el selector) y **Quitar**.
- No hay recorte ni edición de la foto.
- Botones **Guardar** y **Cancelar**.

Estados de error:
- Cada error aparece **junto a su campo** y los datos escritos se conservan (menos la foto).
- Textos exactos:
  - "Ya existe un contacto con ese DNI"
  - "Máximo 5 teléfonos"
  - "Máximo 5 correos"
  - Foto: "Formato no permitido", "Archivo vacío", "Supera 2 MB", "Supera 4000 × 4000 px", "Imagen dañada"
- Textos de ejemplo para otros casos: "Este campo es obligatorio", "El DNI debe tener 8 dígitos", "Teléfono no válido", "Correo no válido", "Teléfono repetido", "Correo repetido".
- Edición simultánea (aviso destacado arriba del formulario, conservando lo escrito): "El contacto fue modificado por otra persona. Vuelve a abrirlo para ver los cambios."

### 4.4 Detalle del contacto (`/contactos/{id}`)
- Foto grande o avatar y nombre completo como título.
- Datos: primer nombre, segundo nombre, apellido paterno, apellido materno, DNI, lista de teléfonos y lista de correos. Un campo opcional vacío se muestra como "—".
- Acciones: **Editar**, **Eliminar** y **Volver a la lista**.
- Mensajes de éxito: "Contacto registrado" (tras crear) y "Contacto actualizado" (tras editar).

Teléfonos con formato legible: `987 654 321`, `(01) 456 7890`, `(044) 123 456`.

### 4.5 Confirmar eliminación (`/contactos/{id}/eliminar`)
- Es una **página**, no una ventana emergente.
- Muestra foto, nombre completo y DNI del contacto.
- Pregunta "¿Eliminar este contacto?" y advierte: "Se borrarán sus teléfonos, correos y foto. Esta acción no se puede deshacer."
- Botones **Eliminar** (rojo) y **Cancelar**.

### 4.6 Lista de usuarios (`/usuarios`, solo ADMIN)
- Título "Usuarios" y botón **Nuevo usuario**.
- Tabla con: **nombre**, **correo**, **rol** (ADMIN o USUARIO), **estado** (Activo o Desactivado) y la acción **Desactivar** o **Reactivar**.
- **No** hay editar, eliminar ni restablecer contraseña.
- Error al desactivar al único administrador activo (texto de ejemplo): "No se puede desactivar al único administrador activo".

### 4.7 Nuevo usuario (`/usuarios/nuevo`, solo ADMIN)
- Campos obligatorios: **Nombre**, **Correo**, **Contraseña inicial** y **Rol** (USUARIO o ADMIN).
- **Nombre** es un solo campo (nombre completo), de máximo 100 caracteres.
- **Correo**: máximo 254 caracteres. Se guarda en minúsculas y no se repite entre usuarios.
- Ayuda bajo la contraseña: "De 8 a 64 caracteres, con al menos una letra y un número".
- Botones **Crear usuario** y **Cancelar**.
- Errores: "Ya existe un usuario con ese correo", "La contraseña es demasiado larga" y la regla de la contraseña.
- Éxito (se ve en la lista): "Usuario creado".

### 4.8 Páginas de error
- **404:** "Contacto no encontrado" y enlace "Volver a la lista".
- **403:** "No tienes permiso para ver esta página" y enlace "Volver a la lista".
- Sin códigos ni detalles técnicos.

## 5. Flujo principal
1. Iniciar sesión → lista de contactos.
2. Lista → Nuevo contacto → Guardar → detalle con "Contacto registrado".
3. Lista → Ver → Editar → Guardar → detalle con "Contacto actualizado".
4. Detalle → Eliminar → confirmar → lista con "Contacto eliminado".
5. Solo ADMIN: Usuarios → Nuevo usuario → lista con "Usuario creado".

## 6. Para poder revisar la maqueta
Añade un pequeño panel flotante, claramente separado del diseño y que no formará parte del producto, para:
- cambiar de rol (ADMIN o USUARIO);
- ver los estados: errores de login, errores del formulario, aviso de edición simultánea, lista sin resultados, mensajes de éxito, 403 y 404.

## 7. Datos de ejemplo (todos ficticios)

**Contactos** (12, para que haya dos páginas):

| Apellido paterno | Apellido materno | Primer nombre | Segundo nombre | DNI | Teléfonos | Correos |
|---|---|---|---|---|---|---|
| Alvarado | Ruiz | Carlos | Andrés | 40000001 | 900 000 001 | carlos.alvarado@ejemplo.pe |
| Cárdenas | Soto | Lucía | — | 40000002 | 900 000 002, (01) 000 0002 | lucia.cardenas@ejemplo.pe |
| Chávez | León | Jorge | Luis | 40000003 | 900 000 003 | jorge.chavez@ejemplo.pe |
| Flores | Díaz | Rosa | María | 40000004 | 900 000 004 | rosa.flores@ejemplo.pe, ventas@ejemplo.pe |
| Huamán | Vega | Pedro | — | 40000005 | (044) 000 005 | pedro.huaman@ejemplo.pe |
| Mendoza | — | Sofía | — | 40000006 | 900 000 006 | sofia.mendoza@ejemplo.pe |
| Núñez | Campos | Iván | — | 40000007 | 900 000 007 | ivan.nunez@ejemplo.pe |
| Paredes | Ríos | Elena | — | 40000008 | 900 000 008 | elena.paredes@ejemplo.pe |
| Pérez | Gómez | Raúl | Alberto | 40000009 | 900 000 009 | raul.perez@ejemplo.pe |
| Quispe | Ñahui | María | — | 01234567 | 900 000 010, (01) 000 0010 | maria.quispe@ejemplo.pe |
| Rojas | Salas | Andrea | — | 40000011 | 900 000 011 | andrea.rojas@ejemplo.pe |
| Zevallos | Ortiz | Martín | — | 40000012 | 900 000 012 | martin.zevallos@ejemplo.pe |

**Usuarios:**

| Nombre | Correo | Rol | Estado |
|---|---|---|---|
| Admin Demo | admin@ejemplo.pe | ADMIN | Activo |
| Ana Torres | ana.torres@ejemplo.pe | USUARIO | Activo |
| Luis Ramos | luis.ramos@ejemplo.pe | USUARIO | Desactivado |

## 8. Lo que NO debe aparecer
- Registro público, recuperación de contraseña o verificación en dos pasos.
- Panel de inicio, gráficos o estadísticas.
- Clasificación en cliente o proveedor, etiquetas, empresas u otros documentos (RUC, pasaporte).
- Importar o exportar (Excel, CSV).
- Papelera, historial de cambios o auditoría.
- Perfil propio, cambio de contraseña o edición de usuarios.
- Filtros avanzados, orden por columnas o selección múltiple.

## 9. Datos que existen (no inventes otros)
La base de datos ya está definida. Las pantallas solo pueden pedir o mostrar estos datos.

| Dato | Se ve en pantalla | No se muestra nunca |
|---|---|---|
| Contacto | Primer nombre, segundo nombre, apellido paterno, apellido materno y DNI | Identificador interno, texto de búsqueda, número de versión y fechas de creación y actualización |
| Teléfono | Solo el número | Identificador interno |
| Correo de contacto | Solo la dirección | Identificador interno |
| Foto (máximo una por contacto) | La imagen, JPG o PNG | Tipo, tamaño y fecha de actualización |
| Usuario | Nombre, correo, rol y estado | Contraseña guardada, intentos fallidos, fin del bloqueo y fecha de creación |

- Un teléfono **no tiene tipo ni etiqueta** (móvil, casa, trabajo) y no hay teléfono o correo "principal".
- Un contacto no tiene dirección, fecha de nacimiento, empresa, notas ni estado.
- En la edición, el número de versión viaja en un campo oculto.
