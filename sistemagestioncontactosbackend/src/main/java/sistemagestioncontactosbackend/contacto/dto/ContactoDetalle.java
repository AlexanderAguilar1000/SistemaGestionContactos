package sistemagestioncontactosbackend.contacto.dto;

import java.util.List;

/**
 * Datos de un contacto tal como se muestran en su detalle (RF-16). Los teléfonos ya llevan formato.
 * El segundo nombre y el apellido materno son null si no se registraron.
 */
public record ContactoDetalle(String primerNombre, String segundoNombre, String apellidoPaterno,
		String apellidoMaterno, String dni, List<String> telefonos, List<String> correos) {
}
