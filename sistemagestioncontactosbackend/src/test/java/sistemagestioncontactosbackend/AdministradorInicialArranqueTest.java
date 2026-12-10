package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * El administrador inicial al arrancar la aplicación de verdad (T-07, RF-06).
 * Cada prueba usa un esquema vacío de la base de pruebas, que se borra al terminar.
 */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class AdministradorInicialArranqueTest {

	private static final String CONTRASENA = "ClaveFicticia2026";

	private final String esquema = "prueba_" + UUID.randomUUID().toString().replace("-", "");

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private PasswordEncoder cifrador;

	@BeforeEach
	void crearElEsquema() {
		jdbc.execute("create schema " + esquema);
	}

	@AfterEach
	void borrarElEsquema() {
		jdbc.execute("drop schema if exists " + esquema + " cascade");
	}

	@Test
	void conLaBaseVaciaCreaUnAdminYAlReiniciarNoCreaOtro(CapturedOutput salida) {
		arrancar("Admin@Ejemplo.PE", CONTRASENA).close();
		arrancar("otro.admin@ejemplo.pe", CONTRASENA).close();

		Map<String, Object> admin = jdbc.queryForMap("select * from " + esquema + ".usuario");
		assertThat(admin)
				.containsEntry("correo", "admin@ejemplo.pe")
				.containsEntry("rol", "ADMIN")
				.containsEntry("activo", true);
		assertThat(cifrador.matches(CONTRASENA, (String) admin.get("contrasena_hash"))).isTrue();
		assertThat(salida.getAll())
				.doesNotContain(CONTRASENA)
				.doesNotContainIgnoringCase("admin@ejemplo.pe");
	}

	@Test
	void sinLasVariablesNoArranca() {
		assertThatThrownBy(() -> arrancar("", "").close())
				.hasStackTraceContaining("ADMIN_CORREO");

		assertThat(usuariosGuardados()).isZero();
	}

	@Test
	void conUnaContrasenaDebilNoArrancaNiLaMuestra(CapturedOutput salida) {
		assertThatThrownBy(() -> arrancar("admin@ejemplo.pe", "debilsinnumero").close())
				.hasStackTraceContaining("ADMIN_CONTRASENA");

		assertThat(salida.getAll()).contains("ADMIN_CONTRASENA").doesNotContain("debilsinnumero");
		assertThat(usuariosGuardados()).isZero();
	}

	private int usuariosGuardados() {
		return jdbc.queryForObject("select count(*) from " + esquema + ".usuario", Integer.class);
	}

	private ConfigurableApplicationContext arrancar(String correo, String contrasena) {
		return new SpringApplicationBuilder(SistemagestioncontactosbackendApplication.class)
				.run("--server.port=0",
						"--spring.datasource.hikari.schema=" + esquema,
						"--spring.jpa.properties.hibernate.default_schema=" + esquema,
						"--app.admin.correo=" + correo,
						"--app.admin.contrasena=" + contrasena);
	}

}
