package sistemagestioncontactosbackend.contacto.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Limpieza y validación de nombres y apellidos (T-18, RF-10). */
class NormalizadorTextoTest {

	private static final String MENSAJE_OBLIGATORIO = "Este campo es obligatorio";

	private static final String MENSAJE_LARGO = "Máximo 50 caracteres";

	private static final String MENSAJE_CARACTERES = "Solo se permiten letras, espacios, apóstrofes y guiones";

	private final NormalizadorTexto normalizador = new NormalizadorTexto();

	// Limpieza

	@Test
	void quitaLosEspaciosDeLosExtremosYReduceLosRepetidos() {
		assertThat(normalizador.limpiar("  José   María ")).isEqualTo("José María");
	}

	@Test
	void trataComoEspaciosLasTabulacionesYElEspacioDeNoSeparacion() {
		//   es el espacio que suele colarse al copiar desde una página o un documento
		assertThat(normalizador.limpiar(" José\t  María\n")).isEqualTo("José María");
	}

	@Test
	void uneLaTildeEscritaAparteConSuLetra() {
		// "e" seguida del acento suelto (́) pasa a ser la letra "é"
		assertThat(normalizador.limpiar("José")).isEqualTo("José");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", " " })
	void dejaVacioUnTextoSinContenido(String texto) {
		assertThat(normalizador.limpiar(texto)).isEmpty();
	}

	// Nombres aceptados

	@ParameterizedTest
	@ValueSource(strings = { "José", "Ñahui", "Güemes", "D'Angelo", "D’Angelo", "Pérez-Gil", "María del Carmen",
			"  José   María " })
	void aceptaTildesEnieDieresisApostrofeGuionYEspacios(String nombre) {
		assertThat(normalizador.validarNombre(nombre, true)).isEmpty();
	}

	@Test
	void aceptaUnNombreDe50Caracteres() {
		assertThat(normalizador.validarNombre("a".repeat(50), true)).isEmpty();
	}

	@Test
	void cuentaElLargoDespuesDeLimpiar() {
		assertThat(normalizador.validarNombre("   " + "a".repeat(50) + "   ", true)).isEmpty();
	}

	@Test
	void cuentaComoUnSoloCaracterLaLetraConLaTildeAparte() {
		assertThat(normalizador.validarNombre("é".repeat(50), true)).isEmpty();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   " })
	void aceptaVacioUnCampoOpcional(String nombre) {
		assertThat(normalizador.validarNombre(nombre, false)).isEmpty();
	}

	// Rechazos

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", " " })
	void rechazaUnCampoObligatorioVacioOSoloConEspacios(String nombre) {
		assertThat(normalizador.validarNombre(nombre, true)).contains(MENSAJE_OBLIGATORIO);
	}

	@Test
	void rechazaUnNombreDe51Caracteres() {
		assertThat(normalizador.validarNombre("a".repeat(51), true)).contains(MENSAJE_LARGO);
	}

	@ParameterizedTest
	@ValueSource(strings = { "José2", "123", "Ana_María", "José.", "<b>", "Иван", "Ⅻ", "José 😀" })
	void rechazaDigitosSimbolosYLetrasNoLatinas(String nombre) {
		assertThat(normalizador.validarNombre(nombre, true)).contains(MENSAJE_CARACTERES);
	}

	@ParameterizedTest
	@ValueSource(strings = { "-", "'", "’", "- '" })
	void rechazaUnNombreSinNingunaLetra(String nombre) {
		assertThat(normalizador.validarNombre(nombre, true)).contains(MENSAJE_CARACTERES);
	}

	@Test
	void validaTambienElContenidoDeUnCampoOpcional() {
		assertThat(normalizador.validarNombre("María3", false)).contains(MENSAJE_CARACTERES);
	}

}
