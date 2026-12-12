package sistemagestioncontactosbackend.contacto.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Etiquetas y lectura del tipo de contacto (spec 002, T-02, RF-19). */
class TipoContactoTest {

	@Test
	void cadaTipoTieneSuEtiquetaEnPantalla() {
		assertThat(TipoContacto.CLIENTE.etiqueta()).isEqualTo("Cliente");
		assertThat(TipoContacto.PROVEEDOR.etiqueta()).isEqualTo("Proveedor");
		assertThat(TipoContacto.AMBOS.etiqueta()).isEqualTo("Ambos");
	}

	@ParameterizedTest
	@ValueSource(strings = { "CLIENTE", "PROVEEDOR", "AMBOS" })
	void reconoceLosTresNombres(String texto) {
		assertThat(TipoContacto.desde(texto)).contains(TipoContacto.valueOf(texto));
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "   ", "VIP", "cliente", "Ambos", "TODOS" })
	void noReconoceNuloVacioNiUnNombreInventado(String texto) {
		assertThat(TipoContacto.desde(texto)).isEqualTo(Optional.empty());
	}

}
