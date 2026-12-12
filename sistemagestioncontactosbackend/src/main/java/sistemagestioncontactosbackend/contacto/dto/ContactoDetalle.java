package sistemagestioncontactosbackend.contacto.dto;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import sistemagestioncontactosbackend.contacto.model.TipoContacto;

/**
 * Datos de un contacto tal como se muestran en su detalle (RF-16). El tipo se muestra con su etiqueta (RF-19). Los teléfonos ya llevan formato.
 * El segundo nombre y el apellido materno son null si no se registraron.
 */
public record ContactoDetalle(String primerNombre, String segundoNombre, String apellidoPaterno,
		String apellidoMaterno, String dni, TipoContacto tipo, List<String> telefonos, List<String> correos,
		boolean tieneFoto) {

	/** Título del detalle: los nombres y apellidos que haya, separados por un espacio. */
	public String nombreCompleto() {
		return Stream.of(primerNombre, segundoNombre, apellidoPaterno, apellidoMaterno)
				.filter(Objects::nonNull)
				.collect(Collectors.joining(" "));
	}

}
