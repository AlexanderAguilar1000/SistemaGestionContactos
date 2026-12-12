package sistemagestioncontactosbackend.contacto.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import sistemagestioncontactosbackend.contacto.model.TipoContacto;

/** Qué tipos incluye cada filtro de la lista (T-08, RF-20). No usa Spring ni base de datos. */
class FiltroTipoTest {

	@Test
	void todosIncluyeLosTresTipos() {
		assertThat(FiltroTipo.TODOS.tiposIncluidos())
				.containsExactlyInAnyOrder(TipoContacto.CLIENTE, TipoContacto.PROVEEDOR, TipoContacto.AMBOS);
	}

	@Test
	void clienteIncluyeAClienteYAAmbosPeroNoAProveedor() {
		assertThat(FiltroTipo.CLIENTE.tiposIncluidos())
				.containsExactlyInAnyOrder(TipoContacto.CLIENTE, TipoContacto.AMBOS)
				.doesNotContain(TipoContacto.PROVEEDOR);
	}

	@Test
	void proveedorIncluyeAProveedorYAAmbosPeroNoACliente() {
		assertThat(FiltroTipo.PROVEEDOR.tiposIncluidos())
				.containsExactlyInAnyOrder(TipoContacto.PROVEEDOR, TipoContacto.AMBOS)
				.doesNotContain(TipoContacto.CLIENTE);
	}

	@Test
	void interpretaElParametroSinDistinguirMayusculas() {
		assertThat(FiltroTipo.desde("CLIENTE")).isEqualTo(FiltroTipo.CLIENTE);
		assertThat(FiltroTipo.desde("cliente")).isEqualTo(FiltroTipo.CLIENTE);
		assertThat(FiltroTipo.desde("PROVEEDOR")).isEqualTo(FiltroTipo.PROVEEDOR);
		assertThat(FiltroTipo.desde("TODOS")).isEqualTo(FiltroTipo.TODOS);
		assertThat(FiltroTipo.desde(null)).isEqualTo(FiltroTipo.TODOS);
	}

	// Filtro no válido (T-09, RF-20): se trata como Todos, sin fallar

	@ParameterizedTest(name = "tipo=\"{0}\"")
	@NullSource
	@ValueSource(strings = { "", "   ", "abc", "AMBOS", "ambos", "VIP", "CLIENTES", "CLIENTE,PROVEEDOR", "%", "' or 1=1 --",
			"<script>", "99999999999999999999" })
	void unFiltroQueNoEsUnaOpcionEsTodos(String texto) {
		assertThat(FiltroTipo.desde(texto)).isEqualTo(FiltroTipo.TODOS);
		assertThat(FiltroTipo.desde(texto).tiposIncluidos())
				.containsExactlyInAnyOrder(TipoContacto.CLIENTE, TipoContacto.PROVEEDOR, TipoContacto.AMBOS);
	}

	@Test
	void unFiltroValidoConEspaciosSeSigueReconociendo() {
		assertThat(FiltroTipo.desde("  proveedor ")).isEqualTo(FiltroTipo.PROVEEDOR);
	}

	@Test
	void cadaFiltroTieneSuEtiquetaEnPantalla() {
		assertThat(FiltroTipo.TODOS.etiqueta()).isEqualTo("Todos");
		assertThat(FiltroTipo.CLIENTE.etiqueta()).isEqualTo("Cliente");
		assertThat(FiltroTipo.PROVEEDOR.etiqueta()).isEqualTo("Proveedor");
	}

}
