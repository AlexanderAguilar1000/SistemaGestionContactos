package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * La sesión se mantiene al cerrar el navegador y al reiniciar el servidor (T-12, RF-03, RNF-04).
 * Arranca la aplicación de verdad, la apaga y la vuelve a arrancar, y hace de navegador
 * con peticiones HTTP. Cada prueba usa un esquema vacío de la base de pruebas, que se borra al terminar.
 */
@SpringBootTest
class SesionPersistenteTest {

	private static final String CORREO = "admin.prueba@ejemplo.pe";

	private static final String CONTRASENA = "ClaveFicticia2026";

	private static final int SIETE_DIAS = (int) Duration.ofDays(7).toSeconds();

	private final String esquema = "prueba_" + UUID.randomUUID().toString().replace("-", "");

	private final HttpClient navegador = HttpClient.newHttpClient();

	@Autowired
	private JdbcTemplate jdbc;

	private ConfigurableApplicationContext servidor;

	@BeforeEach
	void arrancarConUnEsquemaVacio() {
		jdbc.execute("create schema " + esquema);
		arrancar();
	}

	@AfterEach
	void apagarYBorrarElEsquema() {
		servidor.close();
		navegador.close();
		jdbc.execute("drop schema if exists " + esquema + " cascade");
	}

	@Test
	void alIniciarSesionSeGuardaUnaSesionQueAdmite7DiasSinUso() throws Exception {
		iniciarSesion();

		assertThat(jdbc.queryForObject(
				"select max_inactive_interval from " + esquema + ".spring_session where principal_name = ?",
				Integer.class, CORREO))
				.isEqualTo(SIETE_DIAS);
	}

	/** Sin Max-Age el navegador borraría la cookie al cerrarse. */
	@Test
	void laCookieSobreviveAlCierreDelNavegador() throws Exception {
		String cookie = iniciarSesion().headers().allValues("Set-Cookie").stream()
				.filter(valor -> valor.startsWith("SESSION="))
				.findFirst()
				.orElseThrow();

		assertThat(cookie).contains("Max-Age=" + SIETE_DIAS);
	}

	@Test
	void trasReiniciarElServidorSigueDentro() throws Exception {
		String sesion = cookieDeSesion(iniciarSesion());

		reiniciar();

		assertThat(abrirContactos(sesion).statusCode()).isEqualTo(200);
	}

	@Test
	void unaSesionCerradaSigueCerradaTrasReiniciar() throws Exception {
		String sesion = cookieDeSesion(iniciarSesion());
		String pagina = abrirContactos(sesion).body();
		enviar("/logout", sesion, "_csrf=" + codificar(tokenCsrf(pagina)));

		reiniciar();

		HttpResponse<String> respuesta = abrirContactos(sesion);
		assertThat(respuesta.statusCode()).isEqualTo(302);
		assertThat(respuesta.headers().firstValue("Location")).hasValueSatisfying(
				destino -> assertThat(destino).endsWith("/login"));
	}

	private void arrancar() {
		servidor = new SpringApplicationBuilder(SistemagestioncontactosbackendApplication.class)
				.run("--server.port=0",
						"--spring.datasource.hikari.schema=" + esquema,
						"--spring.jpa.properties.hibernate.default_schema=" + esquema,
						"--app.admin.correo=" + CORREO,
						"--app.admin.contrasena=" + CONTRASENA);
	}

	private void reiniciar() {
		servidor.close();
		arrancar();
	}

	/** Como en el navegador: abre el login y envía el formulario con su token CSRF. */
	private HttpResponse<String> iniciarSesion() throws IOException, InterruptedException {
		HttpResponse<String> formulario = navegador.send(peticion("/login").build(),
				HttpResponse.BodyHandlers.ofString());

		HttpResponse<String> respuesta = enviar("/login", cookieDeSesion(formulario),
				"username=" + codificar(CORREO) + "&password=" + codificar(CONTRASENA)
						+ "&_csrf=" + codificar(tokenCsrf(formulario.body())));

		assertThat(respuesta.headers().firstValue("Location")).hasValueSatisfying(
				destino -> assertThat(destino).endsWith("/contactos"));
		return respuesta;
	}

	private HttpResponse<String> abrirContactos(String cookie) throws IOException, InterruptedException {
		return navegador.send(peticion("/contactos").header("Cookie", cookie).build(),
				HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> enviar(String ruta, String cookie, String datos)
			throws IOException, InterruptedException {
		return navegador.send(peticion(ruta)
				.header("Cookie", cookie)
				.header("Content-Type", "application/x-www-form-urlencoded")
				.POST(HttpRequest.BodyPublishers.ofString(datos))
				.build(), HttpResponse.BodyHandlers.ofString());
	}

	/** El puerto cambia en cada arranque, así que se pregunta al servidor actual. */
	private HttpRequest.Builder peticion(String ruta) {
		int puerto = ((WebServerApplicationContext) servidor).getWebServer().getPort();
		return HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
				.header("Accept", "text/html");
	}

	/** Devuelve "SESSION=valor", listo para reenviarlo en la cabecera Cookie. */
	private static String cookieDeSesion(HttpResponse<?> respuesta) {
		return respuesta.headers().allValues("Set-Cookie").stream()
				.filter(valor -> valor.startsWith("SESSION="))
				.map(valor -> valor.split(";")[0])
				.findFirst()
				.orElseThrow();
	}

	private static String tokenCsrf(String pagina) {
		Matcher campo = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(pagina);
		assertThat(campo.find()).isTrue();
		return campo.group(1);
	}

	private static String codificar(String valor) {
		return URLEncoder.encode(valor, StandardCharsets.UTF_8);
	}

}
