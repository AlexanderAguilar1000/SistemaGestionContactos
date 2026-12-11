package sistemagestioncontactosbackend.contacto.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Limpieza y validación de nombres y apellidos (T-18, RF-10) y texto de búsqueda (T-21, RF-15). */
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

	// Texto de búsqueda (T-21, RF-15)

	@Test
	void generaElTextoEnMinusculasYSinTildes() {
		assertThat(normalizador.textoDeBusqueda("María Quispe Ñahui")).isEqualTo("maria quispe nahui");
	}

	@Test
	void daElMismoResultadoConLaTildeUnidaOComoCaracterAparte() {
		// "María" lleva la í completa; "María" lleva una i y el acento suelto
		assertThat(normalizador.textoDeBusqueda("María"))
				.isEqualTo(normalizador.textoDeBusqueda("María"))
				.isEqualTo("maria");
	}

	@ParameterizedTest
	@CsvSource({ "PÉREZ, perez", "Güemes, guemes", "ÑAHUI, nahui", "Àlvaro, alvaro", "D'Angelo, d'angelo",
			"Pérez-Gil, perez-gil" })
	void quitaCualquierMarcaYConservaElRestoDeLosSignos(String texto, String esperado) {
		assertThat(normalizador.textoDeBusqueda(texto)).isEqualTo(esperado);
	}

	@Test
	void uneLosNombresYApellidosSaltandoLosQueEstanVacios() {
		assertThat(normalizador.textoDeBusqueda("  María ", null, "Quispe", "   ")).isEqualTo("maria quispe");
	}

	@Test
	void cabeEnLaColumnaConLosCuatroCamposAlMaximo() {
		// La columna texto_busqueda admite 210 caracteres. İ es la I con punto, la única letra que
		// podría ocupar más al pasar a minúsculas
		String campo = "İ".repeat(50);

		assertThat(normalizador.textoDeBusqueda(campo, campo, campo, campo)).hasSize(203);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   " })
	void daUnTextoVacioSiNoHayContenido(String texto) {
		assertThat(normalizador.textoDeBusqueda(texto)).isEmpty();
	}

}
