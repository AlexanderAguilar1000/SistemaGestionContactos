# Plan 002 — Tipo de contacto (cliente, proveedor o ambos)

Se basa en `spec_2.md` (RF-19, RF-20 y las ampliaciones de RNF-03, RNF-07 y RNF-08), en `docs/constitution.md` y en el plan 001, que sigue vigente en todo lo que este plan no cambia. Cada sección indica entre corchetes los RF que cubre.

## 0. Respeto a la constitución
| Art. | Cómo se cumple |
|---|---|
| 1 Stack simple | No se añade ninguna dependencia. Todo se resuelve con JPA, Thymeleaf y `schema.sql`, que ya están en el proyecto. Tampoco se añade JavaScript nuevo. |
| 2 La spec manda | Cada cambio responde a RF-19 o RF-20. La spec 001 ya indica en su §7 que la clasificación pasó a la spec 002. |
| 3 Lógica separada | El servicio decide qué tipos son válidos y qué tipos incluye cada filtro. El controlador solo pasa el texto recibido y elige la vista. Las plantillas muestran la etiqueta que les llega. |
| 4 Reglas probadas | La matriz de la sección 6 tiene una prueba del caso válido y otra del rechazo para cada regla. |
| 5 Datos íntegros | La columna es `NOT NULL` y tiene un `CHECK` con los tres valores, así que la base también rechaza un tipo vacío o inventado (RNF-03). |
| 6 Español | Enum, columnas, mensajes y etiquetas en español. Los sufijos técnicos quedan en inglés. |
| 7 Seguro por defecto | Las rutas no cambian y siguen exigiendo sesión. El filtro llega por `GET` y no modifica datos. El tipo se envía en los mismos `POST` con CSRF de siempre. |

## 1. Estructura de módulos
Solo cambia el módulo `contacto/`. Se marca con **(nuevo)** lo que se crea y con **(cambia)** lo que se modifica. `foto/`, `usuario/`, `seguridad/` y `config/` no se tocan.

```
sistemagestioncontactosbackend/contacto/
├─ controller/
│  └─ ContactoController (cambia)    GET /contactos recibe también `tipo` y lo pasa como texto al servicio   [RF-20]
├─ dto/
│  ├─ ContactoForm (cambia)          campo `tipo` (String). `vacio()` lo deja en null: nada preseleccionado  [RF-19]
│  ├─ ContactoResumen (cambia)       incluye el tipo, para la columna de la lista                           [RF-19]
│  ├─ ContactoDetalle (cambia)       incluye el tipo, para el detalle                                        [RF-19]
│  └─ PaginaDeContactos (cambia)     incluye el filtro aplicado, para el selector y los enlaces de página   [RF-20]
├─ model/
│  ├─ TipoContacto (nuevo)           enum CLIENTE | PROVEEDOR | AMBOS, con su etiqueta en pantalla          [RF-19]
│  └─ Contacto (cambia)              atributo `tipoContacto`, en el constructor y en `actualizarDatos`      [RF-19]
├─ repository/
│  └─ ContactoRepository (cambia)    las tres consultas de la lista filtran por `tipoContacto in :tipos`    [RF-20]
└─ service/
   ├─ FiltroTipo (nuevo)             enum TODOS | CLIENTE | PROVEEDOR: interpreta el parámetro y dice qué
   │                                 tipos incluye cada filtro                                              [RF-20]
   └─ ContactoService (cambia)       valida el tipo al crear y al editar, lo carga en `paraEditar` y
                                     `detalle`, y aplica el filtro en `buscar`                              [RF-19, RF-20]

resources/
├─ schema.sql (cambia)               añade la columna `tipo_contacto` a `contacto`                          [RF-19, RNF-03]
└─ templates/contactos/
   ├─ formulario.html (cambia)       tres botones de radio, sin ninguno marcado al crear                    [RF-19]
   ├─ detalle.html (cambia)          muestra el tipo                                                        [RF-19]
   └─ lista.html (cambia)            columna "Tipo", selector de filtro en el buscador y enlaces de página
                                     que conservan `q` y `tipo`                                             [RF-19, RF-20]
```

Responsabilidades:
- **`TipoContacto`** vive en `model/` porque es un valor que se guarda en la entidad. Expone `etiqueta()` ("Cliente", "Proveedor", "Ambos") y `desde(String)`, que devuelve `Optional<TipoContacto>`: vacío si el texto es null, está en blanco o no es uno de los tres nombres.
- **`FiltroTipo`** vive en `service/` porque la regla "Cliente incluye a Ambos" es de negocio. Tiene dos métodos:
  - `desde(String)` devuelve `TODOS` si el texto es null, está vacío o no es ninguno de los tres nombres (RF-20). Compara sin distinguir mayúsculas.
  - `tiposIncluidos()`:
    - `TODOS` → {CLIENTE, PROVEEDOR, AMBOS}
    - `CLIENTE` → {CLIENTE, AMBOS}
    - `PROVEEDOR` → {PROVEEDOR, AMBOS}

## 2. Modelo de datos

### 2.1 Cambio en `schema.sql` [RF-19, RNF-03]
`CREATE TABLE IF NOT EXISTS` no modifica una tabla que ya existe (lo advierte la línea 2 de `schema.sql`). Por eso la columna se añade con un `ALTER` justo después de crear `contacto`, como ya se hace con `spring_session.principal_name`:

```sql
-- Tipo de contacto (RF-19). Los contactos que ya existían quedan como CLIENTE.
ALTER TABLE contacto ADD COLUMN IF NOT EXISTS tipo_contacto varchar(10) NOT NULL DEFAULT 'CLIENTE'
    CONSTRAINT ck_contacto_tipo CHECK (tipo_contacto IN ('CLIENTE', 'PROVEEDOR', 'AMBOS'));
-- Sin valor por defecto: a partir de ahora el tipo siempre lo elige la persona (RF-19, RNF-03).
ALTER TABLE contacto ALTER COLUMN tipo_contacto DROP DEFAULT;
```

- **Primer arranque con datos:** la columna se crea. PostgreSQL rellena todas las filas existentes con `'CLIENTE'` en la misma sentencia, y luego se quita el valor por defecto.
- **Arranques siguientes:** `ADD COLUMN IF NOT EXISTS` no hace nada, con su `CHECK` incluido, y `DROP DEFAULT` sobre una columna sin valor por defecto tampoco falla. El script sigue siendo idempotente.
- **Base vacía:** igual que el primer arranque, pero sin filas que rellenar.
- No se usa un bloque `DO $$ … $$`. El separador `;` de `spring.sql.init` partiría el bloque.

| columna | tipo | restricciones |
|---|---|---|
| tipo_contacto | varchar(10) | NOT NULL, CHECK (tipo_contacto IN ('CLIENTE','PROVEEDOR','AMBOS')), sin valor por defecto |

No se crea índice. La justificación está en la decisión 5.6.

### 2.2 Entidad [RF-19]
```java
@Enumerated(EnumType.STRING)
@Column(name = "tipo_contacto", nullable = false, length = 10)
private TipoContacto tipoContacto;
```
`ddl-auto=validate` comprueba al arrancar que la columna existe y es de texto.

### 2.3 Ejemplo en JSON de cómo se representan los datos (todos ficticios)
```json
{
  "contacto": {
    "id": 42,
    "primerNombre": "María",
    "segundoNombre": null,
    "apellidoPaterno": "Quispe",
    "apellidoMaterno": "Ñahui",
    "dni": "01234567",
    "tipoContacto": "AMBOS",
    "telefonos": ["987654321"],
    "correos": ["maria.quispe@ejemplo.pe"],
    "textoBusqueda": "maria quispe nahui",
    "version": 4,
    "creadoEn": "2026-12-10T15:04:05Z",
    "actualizadoEn": "2026-12-12T10:00:00Z"
  },
  "filaDeLaLista": {
    "id": 42,
    "nombreCompleto": "María Quispe Ñahui",
    "dni": "01234567",
    "tipo": "AMBOS",
    "etiquetaTipo": "Ambos",
    "tieneFoto": false
  },
  "paginaDeContactos": {
    "numero": 0,
    "totalPaginas": 1,
    "total": 5,
    "termino": "",
    "filtro": "CLIENTE"
  }
}
```

Qué incluye cada filtro [RF-20]:
| `tipo` recibido | Filtro aplicado | Tipos que se muestran |
|---|---|---|
| sin parámetro, vacío o `TODOS` | TODOS | CLIENTE, PROVEEDOR, AMBOS |
| `CLIENTE` (o `cliente`) | CLIENTE | CLIENTE, AMBOS |
| `PROVEEDOR` | PROVEEDOR | PROVEEDOR, AMBOS |
| `AMBOS`, `abc` u otro | TODOS | CLIENTE, PROVEEDOR, AMBOS |

`AMBOS` no es una opción del filtro, porque la spec ofrece solo Todos, Cliente y Proveedor. Por eso `?tipo=AMBOS` se trata como cualquier otro valor no reconocido.

## 3. Contrato HTTP (equivale al "contrato de la CLI")
La aplicación es web, así que sus "comandos" son las rutas. Solo se listan las que cambian; las demás siguen como en el plan 001. Todos los `POST` siguen exigiendo el token CSRF [RF-05].

| Método y ruta | Entrada nueva | Respuesta y código | RF |
|---|---|---|---|
| GET `/contactos` | `tipo` (opcional): `TODOS`, `CLIENTE` o `PROVEEDOR`. Se combina con `q` y `pagina` | 200. Lista filtrada de 10 en 10, con la columna "Tipo" y el selector mostrando el filtro aplicado. Un `tipo` no reconocido da 200 con el filtro Todos, nunca 400. Sin resultados: "No se encontraron contactos" | RF-19, RF-20 |
| GET `/contactos/nuevo` | — | 200. Formulario con los tres tipos y ninguno marcado | RF-19 |
| POST `/contactos` | `tipo` = `CLIENTE`, `PROVEEDOR` o `AMBOS` | 302 al detalle con "Contacto registrado". Si falta o no es válido: 200 con el formulario, "Elige el tipo de contacto" junto al campo y los demás datos conservados (salvo la foto) | RF-19 |
| GET `/contactos/{id}` | — | 200. El detalle muestra el tipo ("Cliente", "Proveedor" o "Ambos") | RF-19 |
| GET `/contactos/{id}/editar` | — | 200. Formulario con el tipo actual marcado | RF-19 |
| POST `/contactos/{id}` | `tipo`, con las mismas reglas que al crear | 302 al detalle con "Contacto actualizado". 200 con el error junto al campo si falta o no es válido. Edición simultánea: igual que RF-17 (ver riesgo 8.1) | RF-19 |

**Navegación de la lista** [RF-20]:
- El selector de tipo va dentro del mismo formulario `GET` que el buscador. Al pulsar "Buscar" se envían `q` y `tipo`, sin `pagina`, así que siempre se vuelve a la primera página.
- Los enlaces "Anterior", "Siguiente" y los números de página llevan `pagina`, `q` (si hay término) y `tipo` (si no es Todos).
- "Limpiar" aparece si hay término o filtro, y lleva a `/contactos`, que quita los dos.

**Códigos de salida del arranque** [RF-19]:
| Código | Situación |
|---|---|
| `0` | Arranque normal, tanto con la base vacía como con contactos anteriores a esta spec (quedan como CLIENTE). |
| `≠ 0` | `schema.sql` falla al ejecutarse; por ejemplo, porque la base no permite `ALTER TABLE`. |
| `≠ 0` | La entidad `Contacto` tiene `tipoContacto` y la tabla no tiene la columna (`ddl-auto=validate`). |

## 4. Diseño por requisito
- **RF-19 Tipo de contacto:**
  - `ContactoForm.tipo` es un `String`. `ContactoService.validar` lo convierte con `TipoContacto.desde`. Si el resultado está vacío, añade `ErrorDeCampo("tipo", "Elige el tipo de contacto")` a la lista de errores, junto con los demás errores del formulario.
  - `DatosValidados` incluye el tipo. `crear` lo pasa al constructor de `Contacto`, y `actualizar` lo pasa a `actualizarDatos`.
  - `ContactoForm.vacio()` deja `tipo` en null, así que ningún radio aparece marcado. `paraEditar` pone `tipo = contacto.getTipoContacto().name()`, así que aparece marcado el actual.
  - Cuando el formulario vuelve con errores, el radio que se eligió sigue marcado, porque `th:field` lo enlaza con `ContactoForm.tipo`.
  - Los radios llevan `required` como ayuda en pantalla. La regla real la aplica el servicio, porque la petición se puede enviar sin pasar por el navegador.
  - `ContactoDetalle` y `ContactoResumen` llevan el `TipoContacto`. Las plantillas muestran `etiqueta()`.
  - Contactos existentes: los cubre `schema.sql` (sección 2.1), sin código Java.
  - Edición simultánea: cambiar el tipo modifica la entidad, así que `@Version` sube igual que con cualquier otro dato. El aviso al segundo que guarda depende de que el formulario envíe la versión, que es la tarea T-29 de la spec 001 (riesgo 8.1).
- **RF-20 Filtrar por tipo:**
  - `ContactoController.lista` recibe `@RequestParam(required = false) String tipo` y lo pasa tal cual a `servicio.buscar(q, pagina, tipo)`, como ya hace con `pagina`.
  - `ContactoService.buscar` obtiene `FiltroTipo.desde(tipo)` y pasa `filtro.tiposIncluidos()` a la consulta que corresponda: `listar`, `buscarPorTexto` o `buscarPorPrefijoDeDni`. Las tres añaden `and c.tipoContacto in :tipos`, también en su `countQuery`.
  - El orden (`ORDEN_DE_LA_LISTA`), el tamaño de página, el paso a la última página y el escape de comodines no cambian.
  - `PaginaDeContactos` incluye el `FiltroTipo` aplicado y los métodos `hayFiltro()` y `hayTerminoOFiltro()`, que usan los enlaces de página y "Limpiar".
- **RNF-03:** el servicio valida el tipo, y la base lo garantiza con `NOT NULL` y `CHECK`.
- **RNF-07:** la sección 6 añade el filtro a la prueba de rendimiento.

## 5. Decisiones técnicas
| # | Decisión | Por qué | Alternativa descartada |
|---|---|---|---|
| 5.1 | Una columna `tipo_contacto` en `contacto` con tres valores, `AMBOS` incluido | Son tres valores fijos que no cambian. Es lo más simple de consultar, validar y explicar | Una tabla `tipo_contacto` con clave foránea: añade un join, una entidad y datos iniciales para tres valores fijos. Dos booleanos `es_cliente` y `es_proveedor`: permiten el estado "ninguno" y complican el filtro y el formulario |
| 5.2 | Guardar el enum como texto (`EnumType.STRING`) | El valor se lee en la base y no se corrompe si se reordena el enum | `EnumType.ORDINAL`: guarda 0, 1, 2, y reordenar o insertar un valor cambia el significado de los datos guardados |
| 5.3 | `ADD COLUMN IF NOT EXISTS … NOT NULL DEFAULT 'CLIENTE'` seguido de `DROP DEFAULT` en `schema.sql` | Una sola sentencia rellena los contactos existentes (RF-19). Quitar el valor por defecto hace que la base rechace un `INSERT` sin tipo (RNF-03). Sigue el mecanismo de migración del plan 001 (decisión 5.2) | Dejar el `DEFAULT`: un error de código que olvidara el tipo guardaría Cliente sin avisar. Migrar en tres pasos (nullable, `UPDATE`, `SET NOT NULL`): más sentencias para el mismo resultado. Flyway: dependencia fuera del stack |
| 5.4 | `ContactoForm.tipo` como `String`, convertido en el servicio | Un valor inventado llega al servicio y se rechaza con el mensaje de la spec junto al campo, como el resto de reglas (art. 3). Sigue el patrón de `pagina`, que también llega como texto | Enlazar directamente un `TipoContacto` en el DTO: un valor inválido falla en el enlace de Spring con un mensaje técnico, y la regla quedaría fuera del servicio |
| 5.5 | `FiltroTipo` con `tiposIncluidos()`, y siempre `in :tipos` en la consulta (Todos pasa los tres valores) | Una sola forma de consulta para los tres filtros. La regla "incluye a Ambos" está en un único lugar y se prueba sin base de datos | `(:tipo is null or …)`: PostgreSQL no siempre deduce el tipo de un parámetro null. Una consulta por filtro: seis consultas casi iguales. `Specification` o Criteria: más complejidad para un solo filtro |
| 5.6 | Sin índice en `tipo_contacto` | Con tres valores, cada filtro devuelve entre un tercio y dos tercios de la tabla, y PostgreSQL no usaría el índice. Con 10 000 filas, recorrer la tabla cumple RNF-07 | Un índice B-tree en `tipo_contacto`: ocupa espacio y frena las escrituras sin acelerar la lectura |
| 5.7 | Selector `<select name="tipo">` dentro del formulario del buscador | Un único envío lleva `q` y `tipo`, y como no lleva `pagina` siempre vuelve a la primera página (RF-20). No necesita JavaScript | Pestañas o enlaces "Todos / Clientes / Proveedores": cada enlace tendría que repetir el término, y el buscador necesitaría un campo oculto para conservar el filtro. Enviar al cambiar el selector: requiere JavaScript |
| 5.8 | Radios para el tipo en el formulario | Las tres opciones quedan a la vista. Sin ninguno marcado, se cumple "nada preseleccionado" sin una opción vacía artificial | `<select>` con una opción "Elige…": un clic más, y la opción vacía es un valor más que manejar |
| 5.9 | `AMBOS` en un filtro se trata como no reconocido (Todos) | La spec define solo tres opciones de filtro: Todos, Cliente y Proveedor | Un filtro "solo Ambos": no está en la spec (art. 2) |

## 6. Estrategia de pruebas
**Niveles** (los mismos del plan 001):
1. **Unitarias**, sin Spring:
   - `TipoContacto.desde` y `FiltroTipo.desde` y `tiposIncluidos()`;
   - `ContactoService` con repositorios simulados: crear y editar con y sin tipo, y que `buscar` pase los tipos correctos al repositorio.
2. **Base de datos**, contra la base de pruebas: `CHECK`, `NOT NULL`, la migración de datos existentes y las consultas filtradas.
3. **Web**, con `@SpringBootTest` y MockMvc: formulario, detalle, lista, parámetros y enlaces.

**Prueba de la migración** [RF-19]: dentro de una transacción que se revierte al final (en PostgreSQL el DDL es transaccional), la prueba hace esto:
1. Borra la columna `tipo_contacto`.
2. Inserta dos contactos sin tipo.
3. Vuelve a ejecutar `schema.sql` con `ResourceDatabasePopulator`, que es de `spring-jdbc` y ya está en el proyecto.
4. Comprueba que los dos contactos son `CLIENTE` y que un `INSERT` posterior sin tipo falla.

Así se prueba el caso real (una base con datos anteriores a esta spec) sin dejar la base de pruebas alterada.

**Pruebas existentes que hay que adaptar** (regresión, criterio de finalización de la spec):
- `EsquemaContactosTest` inserta contactos por SQL sin tipo. Tras el `DROP DEFAULT` fallaría, así que el `INSERT` debe incluir `tipo_contacto`.
- Las pruebas que construyen `ContactoForm` o `new Contacto(...)` deben dar un tipo:
  - web: `RegistroDeContactoTest`, `GuardarContactoTest`, `EdicionDeContactoTest`, `BuscarContactosTest`, `ListaDeContactosTest`, `DetalleDeContactoTest`, `EliminacionDeContactoTest`, `MostrarFotoTest`, `RegistroDeContactoConFotoTest` y `RegistroSimultaneoDeDniTest`;
  - servicio: `ContactoServiceTest`, `EdicionDeContactoServiceTest` y `EliminacionDeContactoServiceTest`.
- Fuera de añadir el tipo, ninguna de esas pruebas cambia lo que comprueba.

**Rendimiento** [RNF-07]: la prueba con la etiqueta `rendimiento` (T-39 del plan 001) reparte los 10 000 contactos entre los tres tipos y mide también la búsqueda con el filtro Cliente y con el filtro Proveedor.

**Datos de prueba:** siempre ficticios y creados en la propia prueba (art. 7).

**Matriz de pruebas** (cada fila tiene el caso válido ✔ y el de rechazo ✘):
| Regla | ✔ válido | ✘ rechazo | Nivel |
|---|---|---|---|
| RF-19 Tipo obligatorio al crear | Crear con cada uno de los tres tipos; el detalle muestra su etiqueta | Sin tipo, con `VIP` y con `""`: "Elige el tipo de contacto" junto al campo, nombres y DNI conservados y nada guardado | Unitaria y web |
| RF-19 Nada preseleccionado | `GET /contactos/nuevo` muestra los tres radios | Ningún radio sale marcado | Web |
| RF-19 Editar el tipo | El formulario de edición marca el tipo actual. Cambiar de Cliente a Ambos se guarda | Editar con un tipo inválido se rechaza y el tipo guardado no cambia | Unitaria y web |
| RF-19 Edición simultánea | Cambiar el tipo sube la `version` del contacto | Con T-29 hecha: la segunda persona que guarda recibe el aviso de RF-17 | Repositorio y web (riesgo 8.1) |
| RF-19 Mostrar el tipo | La lista y el detalle muestran "Cliente", "Proveedor" o "Ambos" | — (solo muestra datos; el rechazo se cubre en las filas anteriores) | Web |
| RF-19 Contactos existentes | La prueba de migración deja los contactos anteriores como `CLIENTE` y se pueden editar, buscar y eliminar | Un `INSERT` sin tipo después de la migración falla | Base de datos |
| RNF-03 Integridad en la base | `INSERT` con `PROVEEDOR` funciona | `INSERT` con `'VIP'`, con `''` o con `NULL` falla | Base de datos |
| RF-20 Filtro Cliente | Con 3 Cliente, 2 Ambos y 4 Proveedor, devuelve 5 | Ningún Proveedor aparece | Unitaria (`FiltroTipo`) y repositorio |
| RF-20 Filtro Proveedor | Con los mismos datos, devuelve 6 | Ningún Cliente aparece | Unitaria y repositorio |
| RF-20 Todos y filtro no válido | Sin `tipo` y con `TODOS` devuelve los 9 | `?tipo=abc` y `?tipo=AMBOS` responden 200 con los 9, no con un error | Unitaria y web |
| RF-20 Combinado con la búsqueda | Filtro Cliente más "perez" devuelve solo los Cliente o Ambos que contienen "Pérez". También funciona con un prefijo de DNI | Un Proveedor llamado "Pérez" no aparece | Repositorio y web |
| RF-20 Paginación | Con 25 Cliente, la página 2 de Cliente tiene enlaces que conservan `tipo` y `q`. Enviar el buscador vuelve a la página 1 | Una página fuera de rango con filtro muestra la última página filtrada, no la última sin filtrar | Web |
| RF-20 Sin resultados | — | Filtro Cliente sin ningún Cliente ni Ambos muestra "No se encontraron contactos" | Web |
| RNF-07 Rendimiento | Lista y búsqueda con filtro en menos de 1 segundo con 10 000 contactos | — | Rendimiento (a mano) |

## 7. Orden de implementación (un commit por paso)
1. `schema.sql`, enum `TipoContacto` y entidad `Contacto`, con la prueba de migración y las de integridad. En el mismo commit se adaptan las pruebas existentes que insertan o construyen contactos, para no dejar pruebas en rojo (art. 4).
2. `ContactoForm`, validación en `ContactoService`, `paraEditar` y `detalle`, con sus pruebas unitarias.
3. Formulario y detalle en las plantillas, con sus pruebas web.
4. `FiltroTipo`, consultas del repositorio y `buscar`, con sus pruebas unitarias y de repositorio.
5. Lista: columna, selector, enlaces de página y "Limpiar", con sus pruebas web.
6. README: reglas de la spec 002.

## 8. Riesgos conocidos
- **8.1 Edición simultánea pendiente:** RF-19 pide aplicar la regla de RF-17 al cambiar el tipo. Hoy `ContactoForm` no envía la versión, porque T-29 de la spec 001 sigue pendiente. El tipo ya está cubierto por `@Version` en la entidad, pero el aviso a la segunda persona solo funcionará cuando se haga T-29. Esa prueba se escribe junto con T-29.
- **8.2 Validación del esquema del enum:** si Hibernate esperara otro tipo de columna para un enum `STRING` al validar, se fija con `columnDefinition = "varchar(10)"` en `@Column`. Se comprueba en el paso 1, porque la aplicación no arrancaría.
- **8.3 Contactos de prueba existentes:** todos quedan como Cliente. Si alguno era proveedor, hay que corregirlo a mano desde la edición después de migrar.
