# AGENTS.md — Sistema de Gestión de Contactos

## Proyecto
Aplicación web para que una pequeña empresa gestione los contactos de sus clientes y proveedores (nombres y apellidos, DNI, teléfonos, correos y foto), accesible solo para usuarios registrados. Es un monolito en capas (controlador → servicio → repositorio) con vistas renderizadas en el servidor.

- **Base:** Java 21, Spring Boot 4.2.0, Maven (wrapper), Spring Web MVC, Spring Data JPA, PostgreSQL.
- **Vistas:** Thymeleaf.
- **Seguridad y sesión:** Spring Security (login por formulario), Spring Session JDBC (sesiones guardadas en PostgreSQL), cookies HTTP, contraseñas con BCrypt.
- **Código:** todo el proyecto Maven está en `sistemagestioncontactosbackend/`.

Thymeleaf, Spring Session JDBC y la validación de beans forman parte del stack, pero todavía no están en el `pom.xml`.

## Comandos
Ejecutar desde `sistemagestioncontactosbackend/` (la aplicación lee `.env` desde el directorio actual). Requieren PostgreSQL en marcha y las variables `DB_URL_CONTACTOS`, `DB_USERNAME_CONTACTOS` y `DB_PASSWORD_CONTACTOS`. En Linux/macOS usar `./mvnw`.

- Ejecutar: `.\mvnw.cmd spring-boot:run`
- Tests: `.\mvnw.cmd test`
- Compilar: `.\mvnw.cmd compile`
- Lint/formato: no hay herramienta configurada.

### Pruebas
Usan tres dependencias del `pom.xml`, todas con scope `test`:

- `spring-boot-starter-data-jpa-test`
- `spring-boot-starter-security-test`
- `spring-boot-starter-webmvc-test`

Traen las librerías de pruebas, como JUnit (ejecuta los tests), Mockito (simula objetos) y AssertJ (verificaciones). `mvnw` es el Maven Wrapper, que no es una dependencia: ejecuta Maven, y su plugin Surefire corre los tests.

## Estilo y convenciones
- Java 21. Paquete base: `sistemagestioncontactosbackend`.
- Nombres del dominio en español y sin tildes ni `ñ` (`Contacto`, `Telefono`, `buscarPorDni`); sufijos técnicos de Spring en inglés (`ContactoController`, `ContactoService`, `ContactoRepository`).
- Clases en `PascalCase`, métodos y variables en `camelCase`, tablas y columnas en `snake_case`.
- Textos de pantalla, mensajes de error, comentarios y commits en español.
- Archivos en UTF-8.
- Inyección de dependencias por constructor.
- Los controladores no contienen reglas de negocio: van en los servicios.
- Los formularios usan DTOs, nunca entidades JPA directamente.

## Estructura del proyecto
- `sistemagestioncontactosbackend/` → Backend Spring Boot
- `sistemagestioncontactosbackend/src/main/java/sistemagestioncontactosbackend/` → Código backend
- `sistemagestioncontactosbackend/src/test/java/sistemagestioncontactosbackend/` → Pruebas automatizadas

## Reglas
- Lee `docs/constitution.md` y la spec activa en `specs/` antes de tocar código. Si falta alguno o no está claro cuál es la spec activa, pregunta.
- No implementes nada que no esté en la spec. Si falta una regla de negocio, propónla y espera respuesta.
- No añadas dependencias fuera del stack descrito, ni cambies versiones, sin preguntar.
- Valida siempre en el servidor; la validación en pantalla es solo un apoyo.

### Seguridad
- Nunca escribas claves en el código ni las subas al repositorio. No muestres el contenido de `.env`. Toda variable nueva se agrega a `.env.example` con un valor ficticio.
- Contraseñas solo con BCrypt; nunca en texto plano ni en logs.
- Toda ruta exige autenticación salvo el login y los recursos estáticos que este necesite. Las fotos también están protegidas.
- No desactives CSRF.
- La cookie de sesión es `HttpOnly`, `SameSite` y `Secure` en producción.
- La sesión debe mantenerse al cerrar el navegador y al reiniciar el servidor, hasta que la persona cierre sesión: configura la duración de la cookie y de la sesión, no dejes los valores por defecto.
- Fotos subidas: valida tamaño y tipo real del contenido en el servidor, y no uses el nombre original del archivo para guardarlo.
- No registres datos personales (DNI, teléfonos, correos) en logs.

### Git
- Commits pequeños, un cambio por commit, con un mensaje que diga qué cambió.
- No hagas commit ni push sin que te lo pidan. Nunca reescribas el historial.

## Al terminar cualquier tarea
- Ejecuta `.\mvnw.cmd test` y reporta el resultado real. Si no se puede ejecutar, dilo y explica por qué.
- Agrega o actualiza las pruebas de las reglas de negocio y de seguridad que hayas tocado.
- Comprueba con `git status` que no haya claves ni archivos generados por incluir.
- Resume qué cambiaste, por qué, y qué debo revisar yo: tengo que poder explicar cada parte del código.
