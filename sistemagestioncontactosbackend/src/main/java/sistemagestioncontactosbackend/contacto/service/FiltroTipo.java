package sistemagestioncontactosbackend.contacto.service;

import java.util.Arrays;
import java.util.List;

import sistemagestioncontactosbackend.contacto.model.TipoContacto;

/**
 * El filtro por tipo de la lista de contactos (RF-20). Es una regla de negocio: el filtro Cliente incluye
 * también a los contactos Ambos, y el filtro Proveedor también.
 */
public enum FiltroTipo {

	TODOS("Todos", List.of(TipoContacto.CLIENTE, TipoContacto.PROVEEDOR, TipoContacto.AMBOS)),
	CLIENTE("Cliente", List.of(TipoContacto.CLIENTE, TipoContacto.AMBOS)),
	PROVEEDOR("Proveedor", List.of(TipoContacto.PROVEEDOR, TipoContacto.AMBOS));

	private final String etiqueta;

	private final List<TipoContacto> tiposIncluidos;

	FiltroTipo(String etiqueta, List<TipoContacto> tiposIncluidos) {
		this.etiqueta = etiqueta;
		this.tiposIncluidos = tiposIncluidos;
	}

	/** El texto que se muestra en el selector. */
	public String etiqueta() {
		return etiqueta;
	}

	/** Los tipos de contacto que muestra este filtro. */
	public List<TipoContacto> tiposIncluidos() {
		return tiposIncluidos;
	}

	/**
	 * El filtro que corresponde al texto recibido en la dirección, sin distinguir mayúsculas. Un texto null,
	 * vacío o que no es un filtro es Todos: nunca falla (RF-20).
	 */
	public static FiltroTipo desde(String texto) {
		if (texto == null) {
			return TODOS;
		}
		String limpio = texto.strip();
		return Arrays.stream(values()).filter(filtro -> filtro.name().equalsIgnoreCase(limpio)).findFirst()
				.orElse(TODOS);
	}

}
