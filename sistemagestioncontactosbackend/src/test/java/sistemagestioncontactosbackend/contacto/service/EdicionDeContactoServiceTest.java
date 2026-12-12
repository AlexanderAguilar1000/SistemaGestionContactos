package sistemagestioncontactosbackend.contacto.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import sistemagestioncontactosbackend.comun.RecursoNoEncontradoException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException.ErrorDeCampo;
import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.model.Contacto;
import sistemagestioncontactosbackend.contacto.model.CorreoContacto;
import sistemagestioncontactosbackend.contacto.model.TipoContacto;
import sistemagestioncontactosbackend.contacto.model.Telefono;
import sistemagestioncontactosbackend.contacto.repository.ContactoRepository;

/** Reglas de negocio al editar un contacto (T-28, RF-17 y RF-11). Todos los datos son ficticios. */
class EdicionDeContactoServiceTest {

	private static final Long ID = 7L;

	private final ContactoRepository repositorio = mock(ContactoRepository.class);

	private final ContactoService servicio = new ContactoService(repositorio, new NormalizadorTexto(),
			new NormalizadorTelefono(), new NormalizadorCorreo(),
			new sistemagestioncontactosbackend.foto.service.FotoService(),
			mock(sistemagestioncontactosbackend.foto.repository.FotoContactoRepository.class));

	private Contacto existente;

	@BeforeEach
	void existeUnContactoConDosTelefonosYDosCorreos() {
		existente = new Contacto("María", null, "Quispe", "Ñahui", "01234567", TipoContacto.CLIENTE,
				"maria quispe nahui");
		existente.agregarTelefono("987654321");
		existente.agregarTelefono("014567890");
		existente.agregarCorreo("maria@ejemplo.pe");
		existente.agregarCorreo("ventas@ejemplo.pe");
		when(repositorio.findById(ID)).thenReturn(Optional.of(existente));
	}

	// Formulario de edición

	@Test
	void elFormularioDeEdicionTraeLosDatosActualesYFilasVaciasHastaCinco() {
		ContactoForm formulario = servicio.paraEditar(ID);

		assertThat(formulario.getPrimerNombre()).isEqualTo("María");
		assertThat(formulario.getApellidoMaterno()).isEqualTo("Ñahui");
		assertThat(formulario.getDni()).isEqualTo("01234567");
		assertThat(formulario.getTelefonos()).extracting(TelefonoForm::getNumero)
				.containsExactly("987654321", "014567890", null, null, null);
		assertThat(formulario.getCorreos()).extracting(CorreoForm::getCorreo)
				.containsExactly("maria@ejemplo.pe", "ventas@ejemplo.pe", null, null, null);
	}

	@Test
	void editarUnContactoQueNoExisteDaNoEncontrado() {
		when(repositorio.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> servicio.paraEditar(99L)).isInstanceOf(RecursoNoEncontradoException.class)
				.hasMessage("Contacto no encontrado");
		assertThatThrownBy(() -> servicio.actualizar(99L, formularioValido()))
				.isInstanceOf(RecursoNoEncontradoException.class).hasMessage("Contacto no encontrado");
	}

	// Caso válido

	@Test
	void cambiaUnTelefonoAnadeUnCorreoYQuitaOtro() {
		ContactoForm formulario = formularioValido();
		formulario.setTelefonos(telefonos("987654321", "+51 912 345 678"));
		formulario.setCorreos(correos("maria@ejemplo.pe", "Nuevo@Ejemplo.PE"));

		servicio.actualizar(ID, formulario);

		assertThat(existente.getTelefonos()).extracting(Telefono::getNumero)
				.containsExactly("987654321", "912345678");
		assertThat(existente.getCorreos()).extracting(CorreoContacto::getCorreo)
				.containsExactly("maria@ejemplo.pe", "nuevo@ejemplo.pe");
		verify(repositorio).flush();
	}

	@Test
	void actualizaLosNombresYRecalculaElTextoDeBusqueda() {
		ContactoForm formulario = formularioValido();
		formulario.setPrimerNombre("  José   María ");
		formulario.setSegundoNombre("   ");
		formulario.setApellidoPaterno("Pérez");
		formulario.setApellidoMaterno(null);

		servicio.actualizar(ID, formulario);

		assertThat(existente.getPrimerNombre()).isEqualTo("José María");
		assertThat(existente.getSegundoNombre()).isNull();
		assertThat(existente.getApellidoPaterno()).isEqualTo("Pérez");
		assertThat(existente.getApellidoMaterno()).isNull();
		assertThat(existente.getTextoBusqueda()).isEqualTo("jose maria perez");
	}

	@Test
	void conservarSuPropioDniNoEsUnDuplicado() {
		// existsByDniAndIdNot excluye al propio contacto: devuelve false para su DNI
		when(repositorio.existsByDniAndIdNot("01234567", ID)).thenReturn(false);

		servicio.actualizar(ID, formularioValido());

		assertThat(existente.getDni()).isEqualTo("01234567");
		verify(repositorio, never()).existsByDni(anyString());
	}

	// Rechazos

	@Test
	void rechazaQuitarTodosLosTelefonosYNoCambiaNada() {
		ContactoForm formulario = formularioValido();
		formulario.setPrimerNombre("Otra");
		formulario.setTelefonos(telefonos("", "  ", null));

		assertRechazo(formulario, tuple("telefonos", "Ingresa al menos un teléfono"));

		assertThat(existente.getPrimerNombre()).isEqualTo("María");
		assertThat(existente.getTelefonos()).extracting(Telefono::getNumero)
				.containsExactly("987654321", "014567890");
	}

	@Test
	void rechazaQuitarTodosLosCorreos() {
		ContactoForm formulario = formularioValido();
		formulario.setCorreos(correos(""));

		assertRechazo(formulario, tuple("correos", "Ingresa al menos un correo"));
	}

	@Test
	void rechazaElDniDeOtroContacto() {
		when(repositorio.existsByDniAndIdNot("76543210", ID)).thenReturn(true);
		ContactoForm formulario = formularioValido();
		formulario.setDni("76543210");

		assertRechazo(formulario, tuple("dni", "Ya existe un contacto con ese DNI"));

		assertThat(existente.getDni()).isEqualTo("01234567");
	}

	@Test
	void rechazaUnDniDeSieteDigitos() {
		ContactoForm formulario = formularioValido();
		formulario.setDni("1234567");

		assertRechazo(formulario, tuple("dni", "El DNI debe tener 8 dígitos"));
	}

	@Test
	void rechazaUnSextoTelefonoYUnTelefonoRepetidoEnOtroFormato() {
		ContactoForm formulario = formularioValido();
		formulario.setTelefonos(telefonos("987654321", "+51 987 654 321"));
		assertRechazo(formulario, tuple("telefonos[1].numero", "Este teléfono está repetido"));

		formulario.setTelefonos(
				telefonos("900000001", "900000002", "900000003", "900000004", "900000005", "900000006"));
		assertRechazo(formulario, tuple("telefonos", "Máximo 5 teléfonos"));
	}

	/** Dos personas guardan el mismo DNI a la vez: la restricción UNIQUE de la base es la garantía final (RF-11). */
	@Test
	void siLaBaseRechazaElDniAlGuardarDaElMismoMensajeSinMostrarElDni() {
		org.mockito.Mockito.doThrow(new DataIntegrityViolationException(
				"duplicate key value violates unique constraint \"uq_contacto_dni\" Key (dni)=(76543210)"))
				.when(repositorio).flush();
		ContactoForm formulario = formularioValido();
		formulario.setDni("76543210");

		ReglaNegocioException rechazo = catchThrowableOfType(ReglaNegocioException.class,
				() -> servicio.actualizar(ID, formulario));

		assertThat(rechazo).isNotNull();
		assertThat(rechazo.getErrores())
				.containsExactly(new ErrorDeCampo("dni", "Ya existe un contacto con ese DNI"));
		assertThat(rechazo).hasMessageNotContaining("76543210").hasNoCause();
	}

	// Tipo de contacto (T-05, RF-19)

	@Test
	void elFormularioDeEdicionTraeElTipoActual() {
		assertThat(servicio.paraEditar(ID).getTipo()).isEqualTo("CLIENTE");
	}

	@Test
	void cambiaElTipoDeClienteAAmbos() {
		ContactoForm formulario = formularioValido();
		formulario.setTipo("AMBOS");

		servicio.actualizar(ID, formulario);

		assertThat(existente.getTipoContacto()).isEqualTo(TipoContacto.AMBOS);
		verify(repositorio).flush();
	}

	@Test
	void rechazaEditarSinTipoOConUnTipoInventadoYNoCambiaElTipo() {
		for (String tipo : Arrays.asList(null, "", "   ", "VIP", "ambos ")) {
			ContactoForm formulario = formularioValido();
			formulario.setPrimerNombre("Otra");
			formulario.setTipo(tipo);

			assertRechazo(formulario, tuple("tipo", "Elige el tipo de contacto"));

			assertThat(existente.getTipoContacto()).isEqualTo(TipoContacto.CLIENTE);
			assertThat(existente.getPrimerNombre()).isEqualTo("María");
		}
	}

	// Ayudas

	/** El contacto existente, sin cambios. Cada prueba modifica lo que necesita. */
	private ContactoForm formularioValido() {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setApellidoMaterno("Ñahui");
		formulario.setDni("01234567");
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(telefonos("987654321", "014567890"));
		formulario.setCorreos(correos("maria@ejemplo.pe", "ventas@ejemplo.pe"));
		return formulario;
	}

	private static List<TelefonoForm> telefonos(String... numeros) {
		return new ArrayList<>(Arrays.stream(numeros).map(TelefonoForm::new).toList());
	}

	private static List<CorreoForm> correos(String... direcciones) {
		return new ArrayList<>(Arrays.stream(direcciones).map(CorreoForm::new).toList());
	}

	/** La edición se rechaza con exactamente esos errores y sin guardar. */
	private void assertRechazo(ContactoForm formulario, Tuple... errores) {
		ReglaNegocioException rechazo = catchThrowableOfType(ReglaNegocioException.class,
				() -> servicio.actualizar(ID, formulario));

		assertThat(rechazo).isNotNull();
		assertThat(rechazo.getErrores()).extracting(ErrorDeCampo::campo, ErrorDeCampo::mensaje)
				.containsExactly(errores);
		verify(repositorio, never()).flush();
	}

}
