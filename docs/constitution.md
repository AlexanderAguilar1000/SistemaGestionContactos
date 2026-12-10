# Constitución — Sistema de Gestión de Contactos

1. **Stack simple.** Un solo proyecto Maven con el stack de AGENTS.md. Ninguna dependencia nueva sin justificarla en la spec y aprobarla.
2. **La spec manda.** Todo comportamiento del código responde a un requisito en `specs/`. Si el comportamiento cambia, primero se actualiza la spec.
3. **Lógica separada de la interfaz.** Las reglas de negocio van en los servicios. Controladores y plantillas no deciden reglas ni los controladores acceden a repositorios.
4. **Reglas probadas.** Cada regla de negocio y de acceso tiene una prueba del caso válido y otra del rechazo. No se hace commit con pruebas fallando.
5. **Datos persistentes e íntegros.** Contactos, usuarios y sesiones se guardan en PostgreSQL. Lo que debe ser único se garantiza también con restricciones en la base.
6. **Español.** Dominio, pantallas, mensajes, comentarios y commits en español. Los términos técnicos de Java y Spring quedan en inglés.
7. **Seguro por defecto.** Toda ruta exige sesión salvo el login; contraseñas con BCrypt; ninguna clave ni dato personal real en el repositorio.
