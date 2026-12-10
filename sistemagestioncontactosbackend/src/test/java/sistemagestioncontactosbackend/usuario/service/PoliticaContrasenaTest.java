package sistemagestioncontactosbackend.usuario.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Política de contraseñas (T-06, RF-07). */
class PoliticaContrasenaTest {

	private static final String MENSAJE_REGLA =
			"La contraseña debe tener entre 8 y 64 caracteres, con al menos una letra y un número";

	private static final String MENSAJE_DEMASIADO_LARGA = "La contraseña es demasiado larga";

	private final PoliticaContrasena politica = new PoliticaContrasena();

	// Los seis casos de la spec

	@Test
	void rechazaUnaContrasenaSinNumeros() {
		assertThat(politica.validar("abcdefgh")).contains(MENSAJE_REGLA);//aca lo que hace es probar mi codigo llama a la función y prueba y se espera
		                                                                 //que salga mensaje_regla porque no hay ninun numero 
	}

	@Test
	void rechazaUnaContrasenaDeSieteCaracteres() {
		assertThat(politica.validar("abc1234")).contains(MENSAJE_REGLA);
	}

	@Test
	void aceptaUnaContrasenaConLetrasYNumeros() {
		assertThat(politica.validar("clave2026")).isEmpty();
	}

	@Test
	void aceptaUnaContrasenaDe64Caracteres() {
		assertThat(politica.validar("a".repeat(63) + "1")).isEmpty();
	}

	@Test
	void rechazaUnaContrasenaDe65Caracteres() {
		assertThat(politica.validar("a".repeat(64) + "1")).contains(MENSAJE_REGLA);
	}

	@Test
	void rechazaPorDemasiadoLargaUnaContrasenaDe41CaracteresY81Bytes() {
		String contrasena = "ñ".repeat(40) + "1";
		assertThat(contrasena.getBytes(StandardCharsets.UTF_8)).hasSize(81);

		assertThat(politica.validar(contrasena)).contains(MENSAJE_DEMASIADO_LARGA);
	}

	// Límites y otros rechazos

	@Test
	void aceptaUnaContrasenaDeOchoCaracteres() {
		assertThat(politica.validar("abcd1234")).isEmpty();
	}

	@Test
	void aceptaUnaContrasenaDe72BytesExactos() {
		String contrasena = "ñ".repeat(35) + "a1";
		assertThat(contrasena.getBytes(StandardCharsets.UTF_8)).hasSize(72);

		assertThat(politica.validar(contrasena)).isEmpty();
	}

	@Test
	void rechazaUnaContrasenaDe73Bytes() {
		assertThat(politica.validar("ñ".repeat(35) + "ab1")).contains(MENSAJE_DEMASIADO_LARGA);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "12345678", "        " })
	void rechazaUnaContrasenaVaciaOSinLetras(String contrasena) {
		assertThat(politica.validar(contrasena)).contains(MENSAJE_REGLA);
	}

	@Test
	void cuentaCaracteresYNoUnidadesInternasDeJava() {
		// Cada emoji es un solo carácter, aunque Java lo guarde como dos: aquí hay 7.
		assertThat(politica.validar("a1" + "😀".repeat(5))).contains(MENSAJE_REGLA);
	}

}
