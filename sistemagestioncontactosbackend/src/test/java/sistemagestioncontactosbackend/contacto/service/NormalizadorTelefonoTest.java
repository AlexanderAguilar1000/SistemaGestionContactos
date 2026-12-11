package sistemagestioncontactosbackend.contacto.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Validación y normalización de teléfonos peruanos (T-19, RF-12). Todos los números son ficticios. */
class NormalizadorTelefonoTest {

	private final NormalizadorTelefono normalizador = new NormalizadorTelefono();

	// Los tres casos de la tarea

	@ParameterizedTest
	@CsvSource({
			"+51 987 654 321, 987654321",
			"(01) 456-7890,   014567890",
			"+51 44 123456,   044123456" })
	void guardaLosEjemplosDeLaTareaEnFormaNacional(String escrito, String guardado) {
		assertThat(normalizador.normalizar(escrito)).contains(guardado);
	}

	// Móviles

	@ParameterizedTest
	@ValueSource(strings = { "987654321", "987 654 321", "987-654-321", "  987654321  ", "+51987654321",
			"51987654321", "51 987-654-321", "987 654 321" })
	void aceptaUnMovilConOSinPrefijoYSeparadores(String escrito) {
		assertThat(normalizador.normalizar(escrito)).contains("987654321");
	}

	// Fijos de Lima

	@ParameterizedTest
	@ValueSource(strings = { "014567890", "01 456 7890", "01-4567890", "(01)4567890", "+51 1 4567890",
			"5114567890", "+51 (1) 456-7890" })
	void aceptaUnFijoDeLima(String escrito) {
		assertThat(normalizador.normalizar(escrito)).contains("014567890");
	}

	// Fijos de provincias

	@ParameterizedTest
	@ValueSource(strings = { "044123456", "044 123456", "044-123-456", "(044) 123456", "+5144123456",
			"51 44 123456" })
	void aceptaUnFijoDeProvincias(String escrito) {
		assertThat(normalizador.normalizar(escrito)).contains("044123456");
	}

	@Test
	void normalizarUnNumeroYaGuardadoNoLoCambia() {
		// Al editar un contacto, el número guardado vuelve a pasar por aquí
		String guardado = normalizador.normalizar("+51 44 123456").orElseThrow();

		assertThat(normalizador.normalizar(guardado)).contains(guardado);
	}

	// Formato para mostrar (T-23, RF-16)

	@ParameterizedTest
	@CsvSource({
			"987654321, 987 654 321",
			"014567890, (01) 456-7890",
			"044123456, (044) 123-456" })
	void daFormatoAUnNumeroGuardadoParaMostrarlo(String guardado, String mostrado) {
		assertThat(normalizador.formatear(guardado)).isEqualTo(mostrado);
		// Lo que se muestra se puede volver a escribir y da el mismo número
		assertThat(normalizador.normalizar(mostrado)).contains(guardado);
	}

	// Rechazos

	@ParameterizedTest
	@ValueSource(strings = { "812345678", "+51 812 345 678","98765432", "9876543210" })
	void rechazaUnMovilQueNoEmpiezaEn9ONoTieneNueveDigitos(String escrito) {
		assertThat(normalizador.normalizar(escrito)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "4567890", "456-7890", "123456", "14567890", "44123456" })
	void rechazaUnFijoSinCodigoDeArea(String escrito) {
		assertThat(normalizador.normalizar(escrito)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "01456789", "0145678901", "04412345", "0441234567", "004123456" })
	void rechazaUnFijoConDigitosDeMasODeMenos(String escrito) {
		assertThat(normalizador.normalizar(escrito)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "+51 01 4567890", "+51 044 123456", "51 051 987654321", "+51 51 987654321",
			"+54 987654321", "+987654321", "0051 987654321" })
	void rechazaUnPrefijoInternacionalMalEscrito(String escrito) {
		assertThat(normalizador.normalizar(escrito)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "987.654.321", "987654321a", "abc", "987+654321", "98765432١", "(01 4567890",
			"01) 4567890", "()987654321", "987(654)321" })
	void rechazaLetrasSimbolosYParentesisFueraDelCodigoDeArea(String escrito) {
		assertThat(normalizador.normalizar(escrito)).isEmpty();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "-", "+51" })
	void rechazaUnTelefonoSinNumero(String escrito) {
		assertThat(normalizador.normalizar(escrito)).isEmpty();
	}

}
