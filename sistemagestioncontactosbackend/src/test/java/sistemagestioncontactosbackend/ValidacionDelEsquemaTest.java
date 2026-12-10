package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManagerFactory;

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
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypesScanner;

import pruebasesquema.UsuarioConColumnaInexistente;
import pruebasesquema.UsuarioQueCoincide;

/**
 * Hibernate solo valida el esquema y no muestra SQL (T-05, RNF-02, art. 5).
 * La aplicación se arranca sobre un esquema vacío de la base de pruebas, que se borra al terminar.
 */
// si la entidad coincide con su tabla  la aplicación debe arrancar  ,sino no arranca
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class ValidacionDelEsquemaTest {

	private final String esquema = "prueba_" + UUID.randomUUID().toString().replace("-", "");

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void crearElEsquema() {
		jdbc.execute("create schema " + esquema);
	}

	@AfterEach
	void borrarElEsquema() {
		jdbc.execute("drop schema if exists " + esquema + " cascade");
	}

	@Test
	void arrancaSiLaEntidadCoincideConSuTabla() {
		try (ConfigurableApplicationContext aplicacion = arrancar(UsuarioQueCoincide.class)) {
			assertThat(aplicacion.isRunning()).isTrue();
		}
	}

	@Test
	void noArrancaSiLaEntidadNoCoincideConSuTabla() {
		assertThatThrownBy(() -> arrancar(UsuarioConColumnaInexistente.class).close())
				.hasStackTraceContaining("missing column [apodo]");

		// Hibernate no debe haber cambiado la tabla
		assertThat(jdbc.queryForList(
				"select column_name from information_schema.columns where table_schema = ? and table_name = 'usuario'",
				String.class, esquema))
				.contains("correo")
				.doesNotContain("apodo");
	}

	@Test
	void lasConsultasNoAparecenEnLosLogs(CapturedOutput salida) {
		try (ConfigurableApplicationContext aplicacion = arrancar(UsuarioQueCoincide.class)) {
			int antesDeConsultar = salida.getAll().length();

			try (var entidades = aplicacion.getBean(EntityManagerFactory.class).createEntityManager()) {
				entidades.createQuery("select u from UsuarioQueCoincide u", UsuarioQueCoincide.class)
						.getResultList();
			}

			assertThat(salida.getAll().substring(antesDeConsultar))
					.doesNotContain("Hibernate:")
					.doesNotContainIgnoringCase("select");
		}
	}

	private ConfigurableApplicationContext arrancar(Class<?> entidad) {
		return new SpringApplicationBuilder(SistemagestioncontactosbackendApplication.class)
				.initializers(contexto -> ((GenericApplicationContext) contexto).registerBean(
						PersistenceManagedTypes.class, () -> entidadesDeLaAplicacionY(entidad, contexto)))
				.run("--server.port=0",
						"--spring.datasource.hikari.schema=" + esquema,
						"--spring.jpa.properties.hibernate.default_schema=" + esquema);
	}

	/** Las entidades reales hacen falta para que arranquen sus repositorios; se les suma la de prueba. */
	private PersistenceManagedTypes entidadesDeLaAplicacionY(Class<?> entidad, ResourceLoader recursos) {
		List<String> nombres = new ArrayList<>(new PersistenceManagedTypesScanner(recursos)
				.scan(SistemagestioncontactosbackendApplication.class.getPackageName())
				.getManagedClassNames());
		nombres.add(entidad.getName());
		return PersistenceManagedTypes.of(nombres.toArray(String[]::new));
	}

}
