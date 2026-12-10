package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Tablas de usuarios y sesiones (T-03, RF-01 a RF-08).
 * La aplicación se arranca sobre un esquema nuevo y vacío de la base de pruebas,
 * que se borra al terminar. Así no importa lo que ya hubiera en la base.
 */
@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EsquemaUsuariosYSesionesTest {

	private final String esquema = "prueba_" + UUID.randomUUID().toString().replace("-", "");

	@Autowired
	private JdbcTemplate jdbcPrincipal;

	private ConfigurableApplicationContext aplicacion;

	private JdbcTemplate jdbc;

	@BeforeAll
	void arrancarSobreUnEsquemaVacio() {
		jdbcPrincipal.execute("create schema " + esquema);
		aplicacion = arrancar();
		jdbc = aplicacion.getBean(JdbcTemplate.class);
	}

	@AfterAll
	void borrarElEsquema() {
		if (aplicacion != null) {
			aplicacion.close();
		}
		jdbcPrincipal.execute("drop schema if exists " + esquema + " cascade");
	}

	@BeforeEach
	void vaciarUsuarios() {
		jdbc.update("delete from usuario");
	}

	@Test
	void alArrancarConLaBaseVaciaSeCreanLasTablas() {
		assertThat(jdbc.queryForList(
				"select table_name from information_schema.tables where table_schema = ?", String.class, esquema))
				.contains("usuario", "spring_session", "spring_session_attributes");
	}

	@Test
	void arrancarPorSegundaVezNoDaErroresNiBorraDatos() {
		insertarUsuario("ana@ejemplo.pe", "USUARIO");

		assertThatCode(() -> arrancar().close()).doesNotThrowAnyException();

		// El arranque puede añadir el administrador inicial (RF-06): se cuenta solo el dato que ya había.
		assertThat(jdbc.queryForObject(
				"select count(*) from usuario where correo = 'ana@ejemplo.pe'", Integer.class))
				.isEqualTo(1);
	}

	@Test
	void aceptaLosRolesValidosYPoneLosValoresIniciales() {
		insertarUsuario("admin@ejemplo.pe", "ADMIN");
		insertarUsuario("ana@ejemplo.pe", "USUARIO");

		assertThat(jdbc.queryForObject(
				"select count(*) from usuario where activo and intentos_fallidos = 0 and bloqueado_hasta is null",
				Integer.class))
				.isEqualTo(2);
	}

	@Test
	void rechazaUnCorreoConMayusculas() {
		assertThatThrownBy(() -> insertarUsuario("Ana@ejemplo.pe", "USUARIO"))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_usuario_correo_minusculas");
	}

	@Test
	void rechazaUnRolDesconocido() {
		assertThatThrownBy(() -> insertarUsuario("ana@ejemplo.pe", "INVITADO"))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_usuario_rol");
	}

	@Test
	void rechazaUnCorreoRepetido() {
		insertarUsuario("ana@ejemplo.pe", "USUARIO");

		assertThatThrownBy(() -> insertarUsuario("ana@ejemplo.pe", "ADMIN"))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("uq_usuario_correo");
	}

	@Test
	void rechazaUnContadorDeIntentosNegativo() {
		insertarUsuario("ana@ejemplo.pe", "USUARIO");

		assertThatThrownBy(() -> jdbc.update("update usuario set intentos_fallidos = -1"))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_usuario_intentos_fallidos");
	}

	private ConfigurableApplicationContext arrancar() {
		return new SpringApplicationBuilder(SistemagestioncontactosbackendApplication.class)
				.run("--server.port=0", "--spring.datasource.hikari.schema=" + esquema);
	}

	private void insertarUsuario(String correo, String rol) {
		jdbc.update("""
				insert into usuario (nombre, correo, contrasena_hash, rol, creado_en)
				values ('Persona Ficticia', ?, ?, ?, now())
				""", correo, "x".repeat(60), rol);
	}

}
