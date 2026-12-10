package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;

/** Comprueba la plantilla de variables y que las claves reales no entren en git (T-02). */
class VariablesDeEntornoTest {

	@Test
	void laPlantillaListaTodasLasVariablesConValor() throws IOException {
		Properties plantilla = leer(Path.of(".env.example"));

		assertThat(plantilla.stringPropertyNames()).containsExactlyInAnyOrder(
				"DB_URL_CONTACTOS",
				"DB_USERNAME_CONTACTOS",
				"DB_PASSWORD_CONTACTOS",
				"DB_URL_CONTACTOS_TEST",
				"ADMIN_NOMBRE",
				"ADMIN_CORREO",
				"ADMIN_CONTRASENA",
				"COOKIE_SECURE");
		assertThat(plantilla.values()).allSatisfy(valor -> assertThat((String) valor).isNotBlank());
	}

	@Test
	void laPlantillaNoContieneLaClaveReal() throws IOException {
		Path archivoReal = Path.of(".env");
		if (Files.notExists(archivoReal)) {
			return;
		}
		String claveReal = leer(archivoReal).getProperty("DB_PASSWORD_CONTACTOS");
		String claveDeEjemplo = leer(Path.of(".env.example")).getProperty("DB_PASSWORD_CONTACTOS");

		// Se compara como booleano para que un fallo nunca imprima la clave.
		assertThat(claveDeEjemplo.equals(claveReal)).isFalse();
	}

	@Test
	void gitIgnoraElArchivoConLasClaves() throws IOException, InterruptedException {
		assertThat(gitIgnora(".env")).isTrue();
	}

	@Test
	void gitNoIgnoraLaPlantilla() throws IOException, InterruptedException {
		assertThat(gitIgnora(".env.example")).isFalse();
	}

	private Properties leer(Path archivo) throws IOException {
		Properties propiedades = new Properties();
		try (Reader lector = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
			propiedades.load(lector);
		}
		return propiedades;
	}

	/** git check-ignore termina con 0 si la ruta está ignorada y con 1 si no lo está. */
	private boolean gitIgnora(String ruta) throws IOException, InterruptedException {
		int codigo = new ProcessBuilder("git", "check-ignore", "--no-index", "--quiet", ruta)
				.start()
				.waitFor();
		assertThat(codigo).isIn(0, 1);
		return codigo == 0;
	}

}
