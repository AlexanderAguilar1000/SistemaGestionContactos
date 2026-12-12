# Spec 002 — Tipo de contacto (cliente, proveedor o ambos)

Amplía la spec 001. Incorpora lo que la spec 001 dejó fuera de alcance como "Clasificación de contactos como cliente o proveedor". Todo lo que esta spec no menciona sigue como en la 001.

## 1. Contexto y objetivo
La empresa gestiona dos clases de contactos, clientes y proveedores, pero hoy el sistema no permite distinguirlos. Algunas personas o empresas son las dos cosas a la vez.

**Objetivo:** que cada contacto tenga un tipo (cliente, proveedor o ambos), que la persona que lo registra lo elija, y que se pueda filtrar la lista por ese tipo.

## 2. Historias de usuario
- HU-11: Como usuario, quiero indicar al registrar un contacto si es cliente, proveedor o ambos, para clasificarlo desde el principio.
- HU-12: Como usuario, quiero cambiar el tipo de un contacto al editarlo, para mantenerlo al día.
- HU-13: Como usuario, quiero ver el tipo de cada contacto en la lista y en el detalle.
- HU-14: Como usuario, quiero filtrar la lista por clientes o por proveedores, para encontrar rápido el grupo que necesito.

## 3. Requisitos funcionales (criterios en notación EARS)

**RF-19 Tipo de contacto**
- El sistema deberá asignar a todo contacto uno de estos tipos: Cliente, Proveedor o Ambos.
- Cuando un usuario autenticado cree un contacto, el sistema deberá exigirle que elija el tipo. El formulario no deberá tener ningún tipo preseleccionado.
- Si el tipo no se envía o no es uno de los tres valores, entonces el sistema deberá rechazar el registro con el mensaje "Elige el tipo de contacto" junto al campo, y conservar los datos ya ingresados (salvo la foto).
- Cuando un usuario edite un contacto, el sistema deberá mostrar su tipo actual seleccionado y permitirle cambiarlo, con las mismas validaciones que al crear.
- Cuando cambie el tipo de un contacto, el sistema deberá aplicar también la regla de edición simultánea de RF-17.
- El sistema deberá mostrar el tipo del contacto en la lista (RF-15) y en el detalle (RF-16).
- Cuando se aplique esta spec, el sistema deberá asignar el tipo Cliente a todos los contactos que ya existan.

**RF-20 Filtrar por tipo**
- El sistema deberá ofrecer en la lista de contactos un filtro por tipo con tres opciones: Todos, Cliente y Proveedor.
- Cuando se filtre por Cliente, el sistema deberá mostrar los contactos de tipo Cliente y los de tipo Ambos.
- Cuando se filtre por Proveedor, el sistema deberá mostrar los contactos de tipo Proveedor y los de tipo Ambos.
- Cuando se elija Todos, o no se indique filtro, el sistema deberá mostrar los contactos de cualquier tipo.
- Si el filtro recibido no es ninguno de los tres valores, entonces el sistema deberá tratarlo como Todos.
- El filtro deberá combinarse con la búsqueda de RF-15: se muestran los contactos que cumplen el término y el tipo a la vez.
- Cuando se cambie el filtro o el término, el sistema deberá volver a la primera página. Al pasar de página se conservan el filtro y el término.
- Si no hay resultados, el sistema deberá mostrar "No se encontraron contactos".
- El orden y la paginación de RF-15 no cambian.

## 4. Requisitos no funcionales
- **RNF-03 (Integridad), ampliado:** el tipo se valida en el servidor, y la base de datos también debe rechazar un tipo vacío o distinto de los tres valores.
- **RNF-08 (Pruebas), ampliado:** cada regla de esta spec tiene una prueba del caso válido y otra del rechazo.
- **RNF-07 (Rendimiento):** el filtro por tipo no debe llevar la lista y la búsqueda por encima de 1 segundo con 10 000 contactos.

## 5. Casos límite
- Registrar un contacto sin elegir tipo: se rechaza con "Elige el tipo de contacto" y se conserva el resto de lo escrito.
- Enviar el formulario con un tipo inventado (por ejemplo, `VIP`) alterando la petición: se rechaza.
- Filtrar por Cliente cuando solo hay contactos de tipo Proveedor: "No se encontraron contactos".
- Filtrar por Cliente con 3 Cliente, 2 Ambos y 4 Proveedor: aparecen 5 contactos.
- Filtrar por Proveedor con los mismos datos: aparecen 6 contactos.
- Filtro Cliente más la búsqueda "perez": solo los Cliente o Ambos cuyo nombre o apellido contiene "Pérez".
- Estar en la página 3 y cambiar el filtro: se vuelve a la página 1.
- Filtro `?tipo=abc`: se trata como Todos.
- Editar un contacto de Cliente a Ambos: pasa a aparecer también al filtrar por Proveedor.
- Dos personas abren el mismo contacto, una cambia el tipo y la otra guarda después: la segunda recibe el aviso de modificación (RF-17).
- Contactos creados antes de esta spec: aparecen como Cliente y siguen pudiéndose editar, buscar y eliminar.
- Eliminar un contacto, su foto, sus teléfonos y sus correos funciona igual que antes.

## 6. Fuera de alcance
- Más tipos, o tipos que la persona pueda crear o configurar desde la pantalla.
- Asignar varios tipos con una selección múltiple: "Ambos" es un tipo propio.
- Datos que dependan del tipo (condiciones de pago, límites de crédito, etc.).
- Cambiar el tipo de varios contactos a la vez.
- Contadores o estadísticas por tipo.
- Historial de cambios del tipo.
- Exportar por tipo (la exportación sigue fuera de alcance según la spec 001).

## 7. Impacto en la spec 001
- **§7 Fuera de alcance:** la línea "Clasificación de contactos como cliente o proveedor" queda cubierta por esta spec.
- **RF-09 (Crear contacto):** el tipo pasa a ser un dato obligatorio más.
- **RF-15 (Listar y buscar):** se añaden el filtro por tipo y la columna de tipo.
- **RF-16 y RF-17 (Detalle y editar):** muestran y permiten cambiar el tipo.
- **Modelo de datos (plan 001, §2):** la tabla `contacto` incorpora una columna para el tipo. Los detalles de la migración, de las clases y de las pruebas irán en el plan de esta spec.

## 8. Criterios de finalización
- RF-19 y RF-20 están implementados, y sus criterios EARS tienen pruebas automáticas del caso válido y del rechazo.
- Las pruebas pasan al ejecutarlas, incluidas las de la spec 001, que no deben romperse.
- Al arrancar con la base de datos que ya tiene contactos, todos aparecen como Cliente, sin perder ningún dato.
- Se puede comprobar a mano el filtro: Cliente incluye a Ambos y Proveedor incluye a Ambos.
- El README documenta las reglas de esta spec.

## 9. Dudas abiertas
Sin dudas abiertas.
