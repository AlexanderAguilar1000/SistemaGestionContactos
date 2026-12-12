package sistemagestioncontactosbackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.model.Contacto;
import sistemagestioncontactosbackend.contacto.model.CorreoContacto;
import sistemagestioncontactosbackend.contacto.model.Telefono;
import sistemagestioncontactosbackend.contacto.repository.ContactoRepository;
import sistemagestioncontactosbackend.contacto.service.ContactoService;

/**
 * Guardado real de un contacto en la base de pruebas (T-22, RF-09, RF-11, RF-12, RF-13).
 * Cada prueba va en una transacción que se deshace al terminar. Todos los datos son ficticios.
 */
@SpringBootTest
@Transactional
class GuardarContactoTest {

	@Autowired
	private ContactoService servicio;

	@Autowired
	private ContactoRepository repositorio;

	@Autowired
	private EntityManager entidades;

	@Test
	void guardaElContactoConSusTelefonosYCorreos() {
		Long id = servicio.crear(formulario("00000101", "987654321"));

		Contacto guardado = releer(id);

		assertThat(guardado.getDni()).isEqualTo("00000101");
		assertThat(guardado.getTextoBusqueda()).isEqualTo("maria quispe");
		assertThat(guardado.getTelefonos()).extracting(Telefono::getNumero).containsExactly("987654321");
		assertThat(guardado.getCorreos()).extracting(CorreoContacto::getCorreo)
				.containsExactly("compartido@ejemplo.pe");
	}

	@Test
	void aceptaElMismoTelefonoYCorreoEnDosContactos() {
		Long primero = servicio.crear(formulario("00000101", "987654321"));
		Long segundo = servicio.crear(formulario("00000102", "+51 987 654 321"));

		entidades.flush();
		entidades.clear();

		assertThat(List.of(primero, segundo)).allSatisfy(id -> assertThat(
				repositorio.findById(id).orElseThrow().getTelefonos())
				.extracting(Telefono::getNumero).containsExactly("987654321"));
	}

	@Test
	void rechazaUnDniQueYaTieneOtroContacto() {
		servicio.crear(formulario("00000101", "987654321"));

		assertThatThrownBy(() -> servicio.crear(formulario("00000101", "912345678")))
				.isInstanceOfSatisfying(ReglaNegocioException.class, rechazo -> assertThat(rechazo.getErrores())
						.containsExactly(new ReglaNegocioException.ErrorDeCampo("dni",
								"Ya existe un contacto con ese DNI")));
	}

	private ContactoForm formulario(String dni, String telefono) {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni(dni);
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(List.of(new TelefonoForm(telefono)));
		formulario.setCorreos(List.of(new CorreoForm("compartido@ejemplo.pe")));
		return formulario;
	}

	/** Vacía la caché para leer de verdad lo que quedó en la base. */
	private Contacto releer(Long id) {
		entidades.flush();
		entidades.clear();
		return repositorio.findById(id).orElseThrow();
	}

}
