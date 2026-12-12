# Tareas 002 — Tipo de contacto (cliente, proveedor o ambos)

Se basa en `spec_2.md` y en `plan.md` de la spec 002. Sigue la estructura del plan 001. Las tareas están en orden de dependencia y cada una dura entre 20 y 30 minutos. Cada tarea incluye sus pruebas (caso válido y rechazo, art. 4 de la constitución) y termina en un commit propio.

## Fase 0 · Base

- [x] **T-01 · Guardar el tipo de cada contacto en la base** — RF-19, RNF-03
  **Hecho cuando:**
  - Al arrancar con contactos ya registrados, todos quedan como Cliente y no se pierde ningún dato.
  - Insertar a mano un contacto con tipo `VIP`, vacío o sin tipo falla.
  - Al arrancar por segunda vez no hay errores.
  - `.\mvnw.cmd test` sigue en verde: las pruebas de la spec 001 dan un tipo a sus contactos.

## Fase 1 · Registrar y editar

- [x] **T-02 · Elegir el tipo al registrar un contacto** — RF-19
  **Hecho cuando:**
  - "Nuevo contacto" muestra Cliente, Proveedor y Ambos, sin ninguno marcado.
  - Registrar un contacto como Proveedor lleva a su detalle con "Contacto registrado".

- [x] **T-03 · Rechazar un contacto sin tipo o con un tipo inventado** — RF-19, RNF-03
  **Hecho cuando:**
  - Registrar sin elegir tipo muestra "Elige el tipo de contacto" junto al campo y conserva el resto de lo escrito.
  - Enviar el tipo `VIP` alterando la petición se rechaza con el mismo mensaje y no se guarda nada.

- [x] **T-04 · Ver el tipo en el detalle** — RF-19
  **Hecho cuando:**
  - El detalle muestra "Cliente", "Proveedor" o "Ambos".
  - Un contacto registrado antes de esta spec muestra "Cliente".

- [x] **T-05 · Cambiar el tipo al editar un contacto** — RF-19
  **Hecho cuando:**
  - El formulario de edición tiene marcado el tipo actual.
  - Cambiar de Cliente a Ambos se guarda y el detalle muestra "Ambos".
  - Editar con un tipo inválido se rechaza y el tipo guardado no cambia.

- [ ] **T-06 · Avisar si otra persona cambió el tipo antes de guardar** — RF-19, RF-17
  *Requiere T-29 de la spec 001.*
  **Hecho cuando:** con el mismo contacto abierto en dos pestañas, si una cambia el tipo, la segunda en guardar ve "El contacto fue modificado por otra persona…" y conserva lo que escribió.

## Fase 2 · Lista y filtro

- [x] **T-07 · Ver el tipo en la lista de contactos** — RF-19
  **Hecho cuando:**
  - Cada fila de la lista muestra el tipo del contacto.
  - El orden y la paginación de 10 en 10 no cambian.

- [x] **T-08 · Filtrar la lista por Cliente o Proveedor** — RF-20
  **Hecho cuando:**
  - Con 3 Cliente, 2 Ambos y 4 Proveedor:

    | Filtro | Contactos que aparecen |
    |---|---|
    | Cliente | 5 |
    | Proveedor | 6 |
    | Todos | 9 |

  - Filtrar por Cliente cuando solo hay Proveedor muestra "No se encontraron contactos".
  - Un contacto que se edita de Cliente a Ambos pasa a aparecer también al filtrar por Proveedor.

- [x] **T-09 · Tratar un filtro no válido como Todos** — RF-20
  **Hecho cuando:** `?tipo=abc` y `?tipo=AMBOS` muestran todos los contactos, sin una página de error.

- [ ] **T-10 · Combinar el filtro con la búsqueda** — RF-20, RF-15
  **Hecho cuando:**
  - Con el filtro Cliente, "perez" muestra solo los Cliente o Ambos que se llaman "Pérez". Un Proveedor "Pérez" no aparece.
  - Con el filtro Cliente, "0123" muestra solo los Cliente o Ambos cuyo DNI empieza por 0123.

- [ ] **T-11 · Conservar el filtro al pasar de página** — RF-20
  **Hecho cuando:**
  - Con 25 contactos Cliente, ir a la página 2 mantiene el filtro y el término.
  - En la página 3, cambiar el filtro vuelve a la página 1.
  - `?pagina=99` con el filtro Cliente muestra la última página de Cliente.
  - "Limpiar" quita el término y el filtro.

## Fase 3 · Cierre

- [ ] **T-12 · Medir el filtro con 10 000 contactos** — RNF-07
  *Requiere T-39 de la spec 001.*
  **Hecho cuando:**
  - La prueba con la etiqueta `rendimiento` reparte 10 000 contactos ficticios entre los tres tipos.
  - La lista y la búsqueda, con el filtro Cliente y con el filtro Proveedor, responden en menos de 1 segundo.
  - Esa prueba no se ejecuta con `.\mvnw.cmd test` por defecto.

- [ ] **T-13 · Documentar las reglas del tipo en el README** — RF-19, RF-20
  **Hecho cuando:** el README explica:
  - los tres tipos;
  - que el filtro Cliente incluye a Ambos, y el filtro Proveedor también;
  - que los contactos anteriores a esta spec quedaron como Cliente.

- [ ] **T-14 · Verificación final** — RF-19, RF-20
  **Hecho cuando:**
  - `.\mvnw.cmd test` pasa en verde, incluidas las pruebas de la spec 001.
  - Se comprueba a mano que el filtro Cliente incluye a Ambos y que el filtro Proveedor también.
  - Un contacto anterior a la spec se puede editar, buscar y eliminar. Al eliminarlo desaparecen su foto, sus teléfonos y sus correos.
  - `git status` no muestra `.env`, `target/` ni otros archivos generados.
