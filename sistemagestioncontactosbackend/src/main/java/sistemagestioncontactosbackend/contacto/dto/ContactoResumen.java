package sistemagestioncontactosbackend.contacto.dto;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Una fila de la lista de contactos (RF-15). Solo lleva lo que la lista muestra, para no cargar teléfonos
 * ni correos de cada contacto. El segundo nombre y el apellido materno son null si no se registraron.
 */
public record ContactoResumen(Long id, String primerNombre, String segundoNombre, String apellidoPaterno,
		String apellidoMaterno, String dni) {

	/** Los nombres y apellidos que haya, separados por un espacio. */
	public String nombreCompleto() {
		return Stream.of(primerNombre, segundoNombre, apellidoPaterno, apellidoMaterno)
				.filter(Objects::nonNull)
				.collect(Collectors.joining(" "));
	}

}
