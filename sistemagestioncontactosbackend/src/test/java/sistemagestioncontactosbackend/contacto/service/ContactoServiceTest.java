package sistemagestioncontactosbackend.contacto.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import sistemagestioncontactosbackend.comun.ReglaNegocioException;
import sistemagestioncontactosbackend.comun.ReglaNegocioException.ErrorDeCampo;
import sistemagestioncontactosbackend.contacto.dto.ContactoForm;
import sistemagestioncontactosbackend.contacto.dto.CorreoForm;
import sistemagestioncontactosbackend.contacto.dto.TelefonoForm;
import sistemagestioncontactosbackend.contacto.model.Contacto;
import sistemagestioncontactosbackend.contacto.model.CorreoContacto;
import sistemagestioncontactosbackend.contacto.model.Telefono;
import sistemagestioncontactosbackend.contacto.model.TipoContacto;
import sistemagestioncontactosbackend.contacto.repository.ContactoRepository;

/** Reglas de negocio al guardar un contacto (T-22, RF-09, RF-11, RF-12, RF-13). Todos los datos son ficticios. */
class ContactoServiceTest {

	private final ContactoRepository repositorio = mock(ContactoRepository.class);

	private final ContactoService servicio = new ContactoService(repositorio, new NormalizadorTexto(),
			new NormalizadorTelefono(), new NormalizadorCorreo(),
			new sistemagestioncontactosbackend.foto.service.FotoService(),
			mock(sistemagestioncontactosbackend.foto.repository.FotoContactoRepository.class));

	@BeforeEach
	void elRepositorioDevuelveLoQueGuarda() {
		when(repositorio.save(any(Contacto.class))).thenAnswer(llamada -> llamada.getArgument(0));
	}

	// Registro simultáneo del mismo DNI (T-25, RF-11): la restricción UNIQUE de la base es la garantía final

	@Test
	void siLaBaseRechazaElDniPorUnRegistroSimultaneoDaElMismoMensajeSinMostrarElDni() {
		// La comprobación previa no ve el contacto de la otra persona, pero la base sí lo rechaza al guardar
		when(repositorio.existsByDni("01234567")).thenReturn(false);
		when(repositorio.save(any(Contacto.class))).thenThrow(new DataIntegrityViolationException(
				"duplicate key value violates unique constraint \"uq_contacto_dni\" Key (dni)=(01234567)"));

		ReglaNegocioException rechazo = catchThrowableOfType(ReglaNegocioException.class,
				() -> servicio.crear(formularioValido()));

		assertThat(rechazo).isNotNull();
		assertThat(rechazo.getErrores())
				.containsExactly(new ErrorDeCampo("dni", "Ya existe un contacto con ese DNI"));
		assertThat(rechazo).hasMessageNotContaining("01234567").hasNoCause();
	}

	@Test
	void otroErrorDeIntegridadQueNoEsElDniNoSeDisfrazaDeDniRepetido() {
		when(repositorio.save(any(Contacto.class))).thenThrow(new DataIntegrityViolationException(
				"violates check constraint \"ck_telefono_numero\""));

		assertThatThrownBy(() -> servicio.crear(formularioValido()))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// Casos válidos

	@Test
	void guardaUnContactoConLoMinimoYaNormalizado() {
		ContactoForm formulario = formularioValido();
		formulario.setPrimerNombre("  María  ");
		formulario.setSegundoNombre("   ");
		formulario.setApellidoMaterno(null);
		formulario.setTelefonos(telefonos("+51 987 654 321"));
		formulario.setCorreos(correos("Maria.Quispe@Ejemplo.PE"));

		Contacto guardado = crearYCapturar(formulario);

		assertThat(guardado.getPrimerNombre()).isEqualTo("María");
		assertThat(guardado.getSegundoNombre()).isNull();
		assertThat(guardado.getApellidoPaterno()).isEqualTo("Quispe");
		assertThat(guardado.getApellidoMaterno()).isNull();
		assertThat(guardado.getDni()).isEqualTo("01234567");
		assertThat(guardado.getTextoBusqueda()).isEqualTo("maria quispe");
		assertThat(guardado.getTelefonos()).extracting(Telefono::getNumero).containsExactly("987654321");
		assertThat(guardado.getCorreos()).extracting(CorreoContacto::getCorreo)
				.containsExactly("maria.quispe@ejemplo.pe");
	}

	@Test
	void aceptaCincoTelefonosYCincoCorreos() {
		ContactoForm formulario = formularioValido();
		formulario.setTelefonos(telefonos("900000001", "900000002", "900000003", "900000004", "900000005"));
		formulario.setCorreos(correos("a@ejemplo.pe", "b@ejemplo.pe", "c@ejemplo.pe", "d@ejemplo.pe",
				"e@ejemplo.pe"));

		Contacto guardado = crearYCapturar(formulario);

		assertThat(guardado.getTelefonos()).hasSize(5);
		assertThat(guardado.getCorreos()).hasSize(5);
	}

	@Test
	void ignoraLasFilasVaciasYNoLasCuentaParaElMaximo() {
		ContactoForm formulario = formularioValido();
		formulario.setTelefonos(telefonos("900000001", "", "900000002", "   ", null, "900000003", "900000004",
				"900000005"));
		formulario.setCorreos(correos("", "a@ejemplo.pe", null));

		Contacto guardado = crearYCapturar(formulario);

		assertThat(guardado.getTelefonos()).hasSize(5);
		assertThat(guardado.getCorreos()).hasSize(1);
	}

	// Obligatorios (RF-09)

	@Test
	void rechazaUnContactoSinTelefonos() {
		ContactoForm formulario = formularioValido();
		formulario.setTelefonos(telefonos());

		assertRechazo(formulario, tuple("telefonos", "Ingresa al menos un teléfono"));
	}

	@Test
	void rechazaUnContactoSinCorreos() {
		ContactoForm formulario = formularioValido();
		formulario.setCorreos(correos("", "  "));

		assertRechazo(formulario, tuple("correos", "Ingresa al menos un correo"));
	}

	@Test
	void muestraTodosLosErroresALaVezCadaUnoEnSuCampo() {
		assertRechazo(new ContactoForm(),
				tuple("primerNombre", "Este campo es obligatorio"),
				tuple("apellidoPaterno", "Este campo es obligatorio"),
				tuple("dni", "El DNI debe tener 8 dígitos"),
				tuple("tipo", "Elige el tipo de contacto"),
				tuple("telefonos", "Ingresa al menos un teléfono"),
				tuple("correos", "Ingresa al menos un correo"));
	}

	// Tipo de contacto (spec 002, T-03, RF-19, RNF-03)

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "VIP", "cliente", "Ambos", "TODOS", "CLIENTE,VIP" })
	void rechazaUnContactoSinTipoOConUnTipoInventado(String tipo) {
		ContactoForm formulario = formularioValido();
		formulario.setTipo(tipo);

		assertRechazo(formulario, tuple("tipo", "Elige el tipo de contacto"));
	}

	@Test
	void elErrorDelTipoSeSumaAlDeLosDemasCampos() {
		ContactoForm formulario = formularioValido();
		formulario.setTipo("VIP");
		formulario.setDni("123");

		assertRechazo(formulario,
				tuple("dni", "El DNI debe tener 8 dígitos"),
				tuple("tipo", "Elige el tipo de contacto"));
	}

	@Test
	void rechazaLosNombresNoValidosEnSuCampo() {
		ContactoForm formulario = formularioValido();
		formulario.setSegundoNombre("R2D2");
		formulario.setApellidoMaterno("a".repeat(51));

		assertRechazo(formulario,
				tuple("segundoNombre", "Solo se permiten letras, espacios, apóstrofes y guiones"),
				tuple("apellidoMaterno", "Máximo 50 caracteres"));
	}

	// Máximos (RF-09)

	@Test
	void rechazaUnSextoTelefono() {
		ContactoForm formulario = formularioValido();
		formulario.setTelefonos(
				telefonos("900000001", "900000002", "900000003", "900000004", "900000005", "900000006"));

		assertRechazo(formulario, tuple("telefonos", "Máximo 5 teléfonos"));
	}

	@Test
	void rechazaUnSextoCorreo() {
		ContactoForm formulario = formularioValido();
		formulario.setCorreos(correos("a@ejemplo.pe", "b@ejemplo.pe", "c@ejemplo.pe", "d@ejemplo.pe",
				"e@ejemplo.pe", "f@ejemplo.pe"));

		assertRechazo(formulario, tuple("correos", "Máximo 5 correos"));
	}

	// DNI (RF-11)

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "1234567", "123456789", "1234567A", "1234 5678", " 01234567", "0123456١" })
	void rechazaUnDniQueNoSeaDeOchoDigitos(String dni) {
		ContactoForm formulario = formularioValido();
		formulario.setDni(dni);

		assertRechazo(formulario, tuple("dni", "El DNI debe tener 8 dígitos"));
	}

	@Test
	void rechazaUnDniYaUsado() {
		when(repositorio.existsByDni("01234567")).thenReturn(true);

		assertRechazo(formularioValido(), tuple("dni", "Ya existe un contacto con ese DNI"));
	}

	// Teléfonos (RF-12)

	@Test
	void rechazaElMismoTelefonoEscritoEnOtroFormatoEnLaFilaRepetida() {
		ContactoForm formulario = formularioValido();
		formulario.setTelefonos(telefonos("912345678", "", "+51 912 345 678"));

		assertRechazo(formulario, tuple("telefonos[2].numero", "Este teléfono está repetido"));
	}

	@Test
	void rechazaUnTelefonoNoValidoEnSuFila() {
		ContactoForm formulario = formularioValido();
		formulario.setTelefonos(telefonos("987654321", "812345678"));

		assertRechazo(formulario, tuple("telefonos[1].numero", "Teléfono no válido"));
	}

	// Correos (RF-13)

	@Test
	void rechazaElMismoCorreoConOtrasMayusculasEnLaFilaRepetida() {
		ContactoForm formulario = formularioValido();
		formulario.setCorreos(correos("a@ejemplo.pe", "A@Ejemplo.PE"));

		assertRechazo(formulario, tuple("correos[1].correo", "Este correo está repetido"));
	}

	@Test
	void rechazaUnCorreoNoValidoEnSuFila() {
		ContactoForm formulario = formularioValido();
		formulario.setCorreos(correos("sin-arroba"));

		assertRechazo(formulario, tuple("correos[0].correo", "Correo no válido"));
	}

	// Ayudas

	private ContactoForm formularioValido() {
		ContactoForm formulario = new ContactoForm();
		formulario.setPrimerNombre("María");
		formulario.setApellidoPaterno("Quispe");
		formulario.setDni("01234567");
		formulario.setTipo("CLIENTE");
		formulario.setTelefonos(telefonos("987654321"));
		formulario.setCorreos(correos("maria.quispe@ejemplo.pe"));
		return formulario;
	}

	@ParameterizedTest
	@EnumSource(TipoContacto.class)
	void guardaElContactoConElTipoElegido(TipoContacto tipo) {
		ContactoForm formulario = formularioValido();
		formulario.setTipo(tipo.name());

		assertThat(crearYCapturar(formulario).getTipoContacto()).isEqualTo(tipo);
	}

	@ParameterizedTest
	@EnumSource(TipoContacto.class)
	void elDetalleLlevaElTipoDelContacto(TipoContacto tipo) {
		Contacto contacto = new Contacto("María", null, "Quispe", null, "01234567", tipo, "maria quispe");
		when(repositorio.findById(7L)).thenReturn(java.util.Optional.of(contacto));

		assertThat(servicio.detalle(7L).tipo()).isEqualTo(tipo);
	}

	private static List<TelefonoForm> telefonos(String... numeros) {
		return new ArrayList<>(Arrays.stream(numeros).map(TelefonoForm::new).toList());
	}

	private static List<CorreoForm> correos(String... direcciones) {
		return new ArrayList<>(Arrays.stream(direcciones).map(CorreoForm::new).toList());
	}

	private Contacto crearYCapturar(ContactoForm formulario) {
		servicio.crear(formulario);
		ArgumentCaptor<Contacto> guardado = ArgumentCaptor.forClass(Contacto.class);
		verify(repositorio).save(guardado.capture());
		return guardado.getValue();
	}

	/** El contacto se rechaza con exactamente esos errores y no se guarda nada. */
	private void assertRechazo(ContactoForm formulario, Tuple... errores) {
		ReglaNegocioException rechazo = catchThrowableOfType(ReglaNegocioException.class,
				() -> servicio.crear(formulario));

		assertThat(rechazo).isNotNull();
		assertThat(rechazo.getErrores()).extracting(ErrorDeCampo::campo, ErrorDeCampo::mensaje)
				.containsExactly(errores);
		verify(repositorio, never()).save(any());
	}

}
