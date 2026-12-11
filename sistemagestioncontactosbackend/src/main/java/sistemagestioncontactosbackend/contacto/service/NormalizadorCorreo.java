package sistemagestioncontactosbackend.contacto.service;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/** Valida el correo de un contacto y lo deja en la forma en que se guarda: en minúsculas (RF-13). */
@Component
public class NormalizadorCorreo {

	private static final int MAXIMO_TOTAL = 254;

	private static final int MAXIMO_ANTES_DE_LA_ARROBA = 64;

	/** Espacios al principio o al final. (?U) incluye los de Unicode, como el espacio de no separación. */
	private static final Pattern ESPACIOS_EN_LOS_EXTREMOS = Pattern.compile("(?U)^\\s+|\\s+$");

	/** Letras sin tilde, números y los símbolos habituales. */
	private static final String BLOQUE = "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+";

	/** Parte del dominio: hasta 63 letras, números o guiones, sin empezar ni terminar en guion. */
	private static final String PARTE_DE_DOMINIO = "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?";

	/**
	 * Antes de la arroba, bloques separados por un punto. Después, al menos dos partes separadas por un
	 * punto: así el dominio siempre lleva punto.
	 */
	private static final Pattern FORMATO = Pattern.compile(
			BLOQUE + "(?:\\." + BLOQUE + ")*@" + PARTE_DE_DOMINIO + "(?:\\." + PARTE_DE_DOMINIO + ")+");

	/**
	 * @return el correo en minúsculas, o vacío si no es válido
	 */
	public Optional<String> normalizar(String texto) {
		if (texto == null) {
			return Optional.empty();
		}
		String correo = ESPACIOS_EN_LOS_EXTREMOS.matcher(texto).replaceAll("");
		// El largo se comprueba primero, para no analizar textos enormes
		if (correo.length() > MAXIMO_TOTAL || !FORMATO.matcher(correo).matches()
				|| correo.indexOf('@') > MAXIMO_ANTES_DE_LA_ARROBA) {
			return Optional.empty();
		}
		// Locale.ROOT: el resultado no cambia según el idioma del servidor
		return Optional.of(correo.toLowerCase(Locale.ROOT));
	}

}
