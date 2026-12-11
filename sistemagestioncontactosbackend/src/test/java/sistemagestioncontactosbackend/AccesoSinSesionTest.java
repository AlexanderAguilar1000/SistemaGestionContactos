package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Sin sesión no se accede a ninguna ruta y todo formulario exige el token CSRF (T-09, RF-05).
 * Arranca también un servidor real: MockMvc no reproduce la petición interna a /error
 * que hace el servidor cuando responde 403.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class AccesoSinSesionTest {

	@Autowired
	private MockMvc mvc;

	@LocalServerPort
	private int puerto;

	@ParameterizedTest(name = "GET {0}")
	@ValueSource(strings = { "/", "/contactos", "/contactos/nuevo", "/contactos/1", "/contactos/1/foto",
			"/usuarios", "/usuarios/nuevo", "/img/avatar.svg", "/error", "/logout", "/no-existe" })
	void sinSesionCualquierRutaLlevaAlLogin(String ruta) throws Exception {
		mvc.perform(get(ruta))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	/** Con un token válido pero sin sesión, tampoco se puede hacer ninguna acción. */
	@ParameterizedTest(name = "POST {0}")
	@ValueSource(strings = { "/contactos", "/contactos/1", "/contactos/1/eliminar", "/usuarios/nuevo",
			"/usuarios/1/desactivar" })
	void sinSesionCualquierAccionLlevaAlLogin(String ruta) throws Exception {
		mvc.perform(post(ruta).with(csrf()))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void laHojaDeEstilosCargaSinSesion() throws Exception {
		mvc.perform(get("/css/app.css"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.valueOf("text/css")));
	}

	@Test
	void elLoginUsaLaHojaDeEstilos() throws Exception {
		mvc.perform(get("/login"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("href=\"/css/app.css\"")));
	}

	@ParameterizedTest(name = "POST {0}")
	@ValueSource(strings = { "/login", "/logout", "/contactos" })
	void unFormularioSinTokenCsrfRecibe403(String ruta) throws Exception {
		mvc.perform(post(ruta))
				.andExpect(status().isForbidden());
	}

	@Test
	void unTokenCsrfInvalidoRecibe403() throws Exception {
		mvc.perform(post("/contactos").with(csrf().useInvalidToken()))
				.andExpect(status().isForbidden());
	}

	@Test
	void conSesionUnFormularioSinTokenCsrfTambienRecibe403() throws Exception {
		mvc.perform(post("/contactos").with(user("persona@ejemplo.pe")))
				.andExpect(status().isForbidden());
	}

	@Test
	void enElServidorRealUnFormularioSinTokenCsrfRecibe403() throws Exception {
		HttpRequest envio = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/login"))
				.header("Content-Type", "application/x-www-form-urlencoded")
				.header("Accept", "text/html")
				.POST(HttpRequest.BodyPublishers.ofString("username=nadie%40ejemplo.pe&password=ClaveFicticia2026"))
				.build();

		try (HttpClient cliente = HttpClient.newHttpClient()) {
			HttpResponse<Void> respuesta = cliente.send(envio, HttpResponse.BodyHandlers.discarding());

			assertThat(respuesta.statusCode()).isEqualTo(403);
		}
	}

}
