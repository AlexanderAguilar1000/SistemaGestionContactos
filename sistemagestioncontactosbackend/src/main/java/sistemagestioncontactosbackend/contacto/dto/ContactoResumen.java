package sistemagestioncontactosbackend.contacto.dto;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import sistemagestioncontactosbackend.contacto.model.TipoContacto;

/**
 * Una fila de la lista de contactos (RF-15). Solo lleva lo que la lista muestra, para no cargar teléfonos
 * ni correos de cada contacto. El segundo nombre y el apellido materno son null si no se registraron.
 * <code>tipo</code> es cliente, proveedor o ambos (RF-19). <code>tieneFoto</code> permite elegir entre la foto y el avatar sin cargar los bytes de la foto (RF-14).
 */

//DEVUELVE EL NOMBRE COMPLETO DE LOS CONTACTOS  EJMPLO 	"Juan Carlos Pérez Gómez"
public record ContactoResumen(Long id, String primerNombre, String segundoNombre, String apellidoPaterno,
		String apellidoMaterno, String dni, TipoContacto tipo, boolean tieneFoto) {

	/** Los nombres y apellidos que haya, separados por un espacio. */
	public String nombreCompleto() {
		return Stream.of(primerNombre, segundoNombre, apellidoPaterno, apellidoMaterno)
				.filter(Objects::nonNull)
				.collect(Collectors.joining(" "));
	}

}
