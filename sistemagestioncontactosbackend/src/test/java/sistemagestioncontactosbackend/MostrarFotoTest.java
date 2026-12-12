package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * La foto solo se ve con sesión (T-35, RF-05 y RF-14): su ruta, y la lista y el detalle que la muestran.
 * Cada prueba va en una transacción que se deshace al terminar. Los datos y las imágenes son ficticios.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MostrarFotoTest {

	private static final RequestPostProcessor CON_SESION = user("persona@ejemplo.pe");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ContactoService servicio;

	// La ruta de la foto

	@Test
	void sinSesionLaFotoRedirigeAlLogin() throws Exception {
		Long id = contactoConFoto("00000351", "jpg");

		mvc.perform(get("/contactos/{id}/foto", id))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void sinSesionNoSeRevelaSiElContactoTieneFotoOExiste() throws Exception {
		mvc.perform(get("/contactos/{id}/foto", 999_999_999L))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void conSesionResponde200ConLaImagenYSuTipoJpeg() throws Exception {
		byte[] imagen = imagen("jpg");
		Long id = contactoConFoto("00000352", imagen);

		mvc.perform(get("/contactos/{id}/foto", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/jpeg"))
				.andExpect(content().bytes(imagen));
	}

	@Test
	void conSesionUnPngSeRespondeConTipoPng() throws Exception {
		Long id = contactoConFoto("00000353", "png");

		mvc.perform(get("/contactos/{id}/foto", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/png"));
	}

	@Test
	void laRespuestaNoSeGuardaEnCacheYNoSeReinterpreta() throws Exception {
		Long id = contactoConFoto("00000354", "jpg");

		var respuesta = mvc.perform(get("/contactos/{id}/foto", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "private, no-store"))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andReturn().getResponse();
		// Una sola vez cada cabecera: Spring Security no añade la suya encima
		assertThat(respuesta.getHeaders("Cache-Control")).hasSize(1);
		assertThat(respuesta.getHeaders("X-Content-Type-Options")).hasSize(1);
	}

	@Test
	void unContactoSinFotoDa404() throws Exception {
		Long id = servicio.crear(formulario("00000355"));

		mvc.perform(get("/contactos/{id}/foto", id).with(CON_SESION))
				.andExpect(status().isNotFound());
	}

	@Test
	void unContactoQueNoExisteDa404() throws Exception {
		mvc.perform(get("/contactos/{id}/foto", 999_999_999L).with(CON_SESION))
				.andExpect(status().isNotFound());
	}

	@Test
	void unIdQueNoEsUnNumeroDa404() throws Exception {
		mvc.perform(get("/contactos/abc/foto").with(CON_SESION))
				.andExpect(status().isNotFound());
	}

	// El detalle

	@Test
	void elDetalleMuestraLaFotoDelContacto() throws Exception {
		Long id = contactoConFoto("00000356", "jpg");

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("src=\"/contactos/" + id + "/foto\""),
						not(containsString("avatar.svg")))));
	}

	@Test
	void elDetalleSinFotoMuestraElAvatarGenerico() throws Exception {
		Long id = servicio.crear(formulario("00000357"));

		mvc.perform(get("/contactos/{id}", id).with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("avatar.svg"),
						not(containsString("/foto\"")))));
	}

	// La lista

	@Test
	void laListaMuestraLaFotoDeQuienLaTieneYElAvatarDeQuienNo() throws Exception {
		Long conFoto = contactoConFoto("00000358", "png");
		Long sinFoto = servicio.crear(formulario("00000359"));

		mvc.perform(get("/contactos").param("q", "00000358").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("src=\"/contactos/" + conFoto + "/foto\""),
						not(containsString("avatar.svg")))));

		mvc.perform(get("/contactos").param("q", "00000359").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("avatar.svg"),
						not(containsString("/contactos/" + sinFoto + "/foto\"")))));
	}

	@Test
	void laListaNoCargaLosBytesDeLaFotoSoloSuExistencia() throws Exception {
		// La lista usa un enlace a la foto, nunca los bytes incrustados en la página
		contactoConFoto("00000360", "jpg");

		mvc.perform(get("/contactos").param("q", "00000360").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("data:image"))));
	}

	// Ayudas

	private Long contactoConFoto(String dni, String formato) throws IOException {
		return contactoConFoto(dni, imagen(formato), formato);
	}

	private Long contactoConFoto(String dni, byte[] imagen) {
		return contactoConFoto(dni, imagen, "jpg");
	}

	private Long contactoConFoto(String dni, byte[] imagen, String formato) {
		ContactoForm formulario = formulario(dni);
		formulario.setFoto(new MockMultipartFile("foto", "archivo." + formato,
				formato.equals("png") ? "image/png" : "image/jpeg", imagen));
		return servicio.crear(formulario);
	}

	private ContactoForm formulario(String dni) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni(dni);
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(List.of(new TelefonoForm("987654321")));
		formulario.setCorreos(List.of(new CorreoForm("maria@ejemplo.pe")));
		return formulario;
	}

	/** Una imagen real de 8 × 8 píxeles, hecha en memoria. */
	private static byte[] imagen(String formato) throws IOException {
		ByteArrayOutputStream salida = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), formato, salida);
		return salida.toByteArray();
	}

}
