package sistemagestioncontactosbackend.contacto.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Validación de correos de contacto (T-20, RF-13). Todos los correos son ficticios. */
class NormalizadorCorreoTest {

	private final NormalizadorCorreo normalizador = new NormalizadorCorreo();

	// Correos aceptados

	@Test
	void guardaElCorreoEnMinusculas() {
		assertThat(normalizador.normalizar("Ana@Ejemplo.PE")).contains("ana@ejemplo.pe");
	}

	@Test
	void pasaAMinusculasIgualAunqueElServidorEsteEnTurco() {
		// En turco, la minúscula de "I" no es "i": no debe depender del idioma del equipo
		Locale anterior = Locale.getDefault();
		Locale.setDefault(Locale.forLanguageTag("tr-TR"));
		try {
			assertThat(normalizador.normalizar("INES@EJEMPLO.PE")).contains("ines@ejemplo.pe");
		}
		finally {
			Locale.setDefault(anterior);
		}
	}

	@Test
	void quitaLosEspaciosDeLosExtremos() {
		assertThat(normalizador.normalizar("  ana@ejemplo.pe ")).contains("ana@ejemplo.pe");
	}

	@ParameterizedTest
	@ValueSource(strings = { "ana.torres@ejemplo.pe", "ana_torres@ejemplo.pe", "ana-torres@ejemplo.pe",
			"ana+ventas@ejemplo.pe", "o'neill@ejemplo.pe", "ana2@ejemplo.com.pe", "ana@mi-empresa.pe" })
	void aceptaLasFormasHabituales(String correo) {
		assertThat(normalizador.normalizar(correo)).contains(correo);
	}

	@Test
	void aceptaUnCorreoDe254Caracteres() {
		String correo = correoDe(64, 61);
		assertThat(correo).hasSize(254);

		assertThat(normalizador.normalizar(correo)).contains(correo);
	}

	// Rechazos

	@ParameterizedTest
	@ValueSource(strings = { "ana.ejemplo.pe", "ana", "@ejemplo.pe", "ana@", "ana@@ejemplo.pe",
			"ana@torres@ejemplo.pe" })
	void rechazaUnCorreoSinArrobaOSinUnaDeSusPartes(String correo) {
		assertThat(normalizador.normalizar(correo)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "ana@ejemplo", "ana@localhost", "ana@.pe", "ana@ejemplo.", "ana@ejemplo..pe",
			"ana@-ejemplo.pe", "ana@ejemplo-.pe", "ana@ejem_plo.pe" })
	void rechazaUnDominioSinPuntoOMalFormado(String correo) {
		assertThat(normalizador.normalizar(correo)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { ".ana@ejemplo.pe", "ana.@ejemplo.pe", "ana..torres@ejemplo.pe", "ana torres@ejemplo.pe",
			"ana@ejem plo.pe", "ana,torres@ejemplo.pe", "<ana>@ejemplo.pe", "añá@ejemplo.pe", "ana@peña.pe",
			// K es el signo Kelvin: al pasarlo a minúsculas se convertiría en una "k" normal
			"Karla@ejemplo.pe" })
	void rechazaCaracteresNoPermitidosYPuntosMalPuestos(String correo) {
		assertThat(normalizador.normalizar(correo)).isEmpty();
	}

	@Test
	void rechazaUnCorreoDeMasDe254Caracteres() {
		String correo = correoDe(64, 62);
		assertThat(correo).hasSize(255);

		assertThat(normalizador.normalizar(correo)).isEmpty();
	}

	@Test
	void rechazaMasDe64CaracteresAntesDeLaArroba() {
		assertThat(normalizador.normalizar("a".repeat(65) + "@ejemplo.pe")).isEmpty();
	}

	@Test
	void rechazaUnaParteDelDominioDeMasDe63Caracteres() {
		assertThat(normalizador.normalizar("ana@" + "a".repeat(64) + ".pe")).isEmpty();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   " })
	void rechazaUnCorreoVacio(String correo) {
		assertThat(normalizador.normalizar(correo)).isEmpty();
	}

	/** Correo con un dominio de tres partes: dos de 63 caracteres y la última del largo pedido. */
	private String correoDe(int antesDeLaArroba, int ultimaParte) {
		return "a".repeat(antesDeLaArroba) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(ultimaParte);
	}

}
