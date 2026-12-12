package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * Registro de un contacto con foto (T-34, RF-14 y RF-09). Cada prueba va en una transacción que se
 * deshace al terminar. Todos los datos y las imágenes son ficticios y se crean en memoria.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegistroDeContactoConFotoTest {

	private static final RequestPostProcessor CON_SESION = user("persona@ejemplo.pe");

	private static final String NOMBRE_ORIGINAL = "mi-foto-personal-ficticia.jpg";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private ContactoService servicio;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManager entidades;

	// Caso válido

	@Test
	void registrarConFotoGuardaUnaFilaEnFotoContactoConSuTipoYSuPeso() throws Exception {
		byte[] imagen = imagen("jpg");

		mvc.perform(envio("00000341", new MockMultipartFile("foto", NOMBRE_ORIGINAL, "image/jpeg", imagen)))
				.andExpect(status().isFound())
				.andExpect(redirectedUrlPattern("/contactos/*"))
				.andExpect(flash().attribute("aviso", "Contacto registrado"));

		entidades.flush();
		Map<String, Object> fila = jdbc.queryForMap("""
				select f.tipo, f.datos, f.tamano_bytes from foto_contacto f
				join contacto c on c.id = f.contacto_id where c.dni = '00000341'
				""");
		assertThat(fila.get("tipo")).isEqualTo("image/jpeg");
		assertThat((byte[]) fila.get("datos")).isEqualTo(imagen);
		assertThat(fila.get("tamano_bytes")).isEqualTo(imagen.length);
	}

	@Test
	void registrarConUnPngGuardaElTipoPng() throws Exception {
		mvc.perform(envio("00000342", new MockMultipartFile("foto", "otra.png", "image/png", imagen("png"))))
				.andExpect(status().isFound());

		entidades.flush();
		assertThat(jdbc.queryForObject("""
				select f.tipo from foto_contacto f join contacto c on c.id = f.contacto_id
				where c.dni = '00000342'
				""", String.class)).isEqualTo("image/png");
	}

	@Test
	void elNombreOriginalDelArchivoNoSeGuardaEnNingunaParte() throws Exception {
		mvc.perform(envio("00000343", new MockMultipartFile("foto", NOMBRE_ORIGINAL, "image/jpeg", imagen("jpg"))))
				.andExpect(status().isFound());

		entidades.flush();
		// La tabla no tiene ninguna columna para el nombre...
		assertThat(jdbc.queryForList("""
				select column_name from information_schema.columns
				where table_name = 'foto_contacto' and table_schema = current_schema()
				""", String.class)).containsExactlyInAnyOrder("contacto_id", "tipo", "datos", "tamano_bytes",
				"actualizado_en");
		// ... y tampoco aparece dentro de los bytes guardados
		byte[] guardado = jdbc.queryForObject("""
				select f.datos from foto_contacto f join contacto c on c.id = f.contacto_id
				where c.dni = '00000343'
				""", byte[].class);
		assertThat(new String(guardado, StandardCharsets.ISO_8859_1)).doesNotContain("mi-foto-personal");
	}

	@Test
	void sinFotoElContactoSeRegistraYNoHayFilaEnFotoContacto() throws Exception {
		// Un navegador sin archivo elegido envía la parte vacía y sin nombre
		mvc.perform(envio("00000344", new MockMultipartFile("foto", "", "application/octet-stream", new byte[0])))
				.andExpect(status().isFound())
				.andExpect(flash().attribute("aviso", "Contacto registrado"));

		entidades.flush();
		assertThat(contarContactosConDni("00000344")).isEqualTo(1);
		assertThat(contarFotos()).isZero();
	}

	@Test
	void sinLaParteDeFotoElContactoTambienSeRegistra() throws Exception {
		mvc.perform(envio("00000345", null)).andExpect(status().isFound());

		entidades.flush();
		assertThat(contarContactosConDni("00000345")).isEqualTo(1);
		assertThat(contarFotos()).isZero();
	}

	// Rechazos: el motivo va junto al campo, el resto se conserva y no se guarda nada

	@Test
	void unPdfConNombreJpgSeRechazaJuntoAlCampoFotoYConservaLoEscrito() throws Exception {
		byte[] pdf = "%PDF-1.7\n1 0 obj\n<< >>\nendobj\n".getBytes(StandardCharsets.US_ASCII);

		mvc.perform(envio("00000346", new MockMultipartFile("foto", "falsa.jpg", "image/jpeg", pdf)))
				.andExpect(status().isOk())
				.andExpect(view().name("contactos/formulario"))
				.andExpect(model().attributeHasFieldErrors("contacto", "foto"))
				.andExpect(model().errorCount(1))
				.andExpect(content().string(allOf(
						containsString("Formato no permitido"),
						containsString("value=\"00000346\""),
						containsString("value=\"Quispe\""),
						containsString("value=\"987654321\""),
						containsString("value=\"maria@ejemplo.pe\""))));

		entidades.flush();
		assertThat(contarContactosConDni("00000346")).isZero();
		assertThat(contarFotos()).isZero();
	}

	@Test
	void unArchivoVacioConNombreSeRechazaComoArchivoVacio() throws Exception {
		mvc.perform(envio("00000347", new MockMultipartFile("foto", "vacia.png", "image/png", new byte[0])))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "foto"))
				.andExpect(content().string(containsString("Archivo vacío")));

		entidades.flush();
		assertThat(contarContactosConDni("00000347")).isZero();
	}

	@Test
	void unArchivoDeUnByteMasDeDosMegabytesSeRechazaComoDemasiadoPesado() throws Exception {
		byte[] pesado = new byte[2_097_153];
		pesado[0] = (byte) 0xFF;
		pesado[1] = (byte) 0xD8;
		pesado[2] = (byte) 0xFF;

		mvc.perform(envio("00000348", new MockMultipartFile("foto", "grande.jpg", "image/jpeg", pesado)))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "foto"))
				.andExpect(content().string(containsString("Supera 2 MB")));

		entidades.flush();
		assertThat(contarContactosConDni("00000348")).isZero();
	}

	@Test
	void elErrorDeLaFotoSeMuestraJuntoConLosDeLosOtrosCampos() throws Exception {
		byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes(StandardCharsets.UTF_8);

		mvc.perform(envio("1234567", new MockMultipartFile("foto", "dibujo.png", "image/png", svg)))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "dni", "foto"))
				.andExpect(content().string(allOf(
						containsString("El DNI debe tener 8 dígitos"), containsString("Formato no permitido"))));
	}

	// Si el contacto no se guarda, tampoco queda la foto

	@Test
	void conUnDniDuplicadoNoSeGuardaNiElContactoNiLaFoto() throws Exception {
		servicio.crear(contactoValido("00000349"));
		entidades.flush();
		long contactosAntes = contarContactosConDni("00000349");
		long fotosAntes = contarFotos();

		mvc.perform(envio("00000349", new MockMultipartFile("foto", NOMBRE_ORIGINAL, "image/jpeg", imagen("jpg"))))
				.andExpect(status().isOk())
				.andExpect(model().attributeHasFieldErrors("contacto", "dni"))
				.andExpect(content().string(containsString("Ya existe un contacto con ese DNI")));

		entidades.flush();
		assertThat(contarContactosConDni("00000349")).isEqualTo(contactosAntes);
		assertThat(contarFotos()).isEqualTo(fotosAntes);
	}

	// El formulario

	@Test
	void elFormularioNuevoOfreceElCampoDeFotoYEnviaMultipart() throws Exception {
		mvc.perform(get("/contactos/nuevo").with(CON_SESION))
				.andExpect(status().isOk())
				.andExpect(content().string(allOf(
						containsString("enctype=\"multipart/form-data\""),
						containsString("type=\"file\""), containsString("name=\"foto\""))));
	}

	// Ayudas

	/** Un envío completo y válido, salvo lo que cada prueba cambie. foto puede ser null. */
	private MockMultipartHttpServletRequestBuilder envio(String dni, MockMultipartFile foto) {
		MockMultipartHttpServletRequestBuilder peticion = multipart("/contactos");
		if (foto != null) {
			peticion.file(foto);
		}
		peticion.with(CON_SESION).with(csrf())
				.param("primerNombre", "María")
				.param("apellidoPaterno", "Quispe")
				.param("dni", dni)
				.param("tipo", "CLIENTE")
				.param("telefonos[0].numero", "987654321")
				.param("correos[0].correo", "maria@ejemplo.pe");
		return peticion;
	}

	/** Una imagen real de 8 × 8 píxeles, hecha en memoria. */
	private static byte[] imagen(String formato) throws IOException {
		BufferedImage dibujo = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream salida = new ByteArrayOutputStream();
		ImageIO.write(dibujo, formato, salida);
		return salida.toByteArray();
	}

	private ContactoForm contactoValido(String dni) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni(dni);
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(List.of(new TelefonoForm("987654321")));
		formulario.setCorreos(List.of(new CorreoForm("maria@ejemplo.pe")));
		return formulario;
	}

	private long contarContactosConDni(String dni) {
		return jdbc.queryForObject("select count(*) from contacto where dni = ?", Long.class, dni);
	}

	private long contarFotos() {
		return jdbc.queryForObject("select count(*) from foto_contacto", Long.class);
	}

}
