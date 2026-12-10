package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

/** Las pruebas nunca deben tocar la base de desarrollo (T-02). */
@SpringBootTest
class BaseDePruebasTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private Environment entorno;

	@Test
	void seConectaALaBaseDePruebas() {
		assertThat(baseConectada()).isEqualTo(nombreDeBase("DB_URL_CONTACTOS_TEST"));
	}

	@Test
	void noSeConectaALaBaseDeDesarrollo() {
		assertThat(baseConectada()).isNotEqualTo(nombreDeBase("DB_URL_CONTACTOS"));
	}

// se conecta a la base de datos actual 
	private String baseConectada() {
		return jdbcTemplate.queryForObject("select current_database()", String.class);
	}

	/** Devuelve solo el nombre de la base, para no mostrar la URL completa si la prueba falla. */
	private String nombreDeBase(String variable) {
		String url = entorno.getProperty(variable);
		assertThat(url != null && !url.isBlank()).as("falta la variable %s", variable).isTrue();
		String sinParametros = url.split("\\?", 2)[0];
		return sinParametros.substring(sinParametros.lastIndexOf('/') + 1);
	}

}
