package sistemagestioncontactosbackend.contacto.service;

import java.text.Normalizer;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/** Limpia y valida los nombres y apellidos de un contacto (RF-10). */
@Component
public class NormalizadorTexto {

	private static final int MAXIMO_CARACTERES = 50;

	/** Uno o más espacios seguidos. (?U) incluye los de Unicode, como el espacio de no separación. */
	private static final Pattern ESPACIOS = Pattern.compile("(?U)\\s+");

	/** Letras del alfabeto latino, espacio, apóstrofe (recto o curvo) y guion. */
	private static final Pattern CARACTERES_PERMITIDOS = Pattern.compile("[[\\p{IsLatin}&&\\p{L}] '’\\-]+");

	private static final String MENSAJE_OBLIGATORIO = "Este campo es obligatorio";

	private static final String MENSAJE_LARGO = "Máximo 50 caracteres";

	private static final String MENSAJE_CARACTERES = "Solo se permiten letras, espacios, apóstrofes y guiones";

	/**
	 * Deja el texto como se debe guardar: con la tilde unida a su letra (forma NFC), sin espacios en los
	 * extremos y con un solo espacio entre palabras.
	 *
	 * @return el texto limpio, o una cadena vacía si no había contenido
	 */
	public String limpiar(String texto) {
		if (texto == null) {
			return "";
		}
		String unido = Normalizer.normalize(texto, Normalizer.Form.NFC);
		// Primero se convierten todos los espacios en el normal, y así strip() quita los de los extremos
		return ESPACIOS.matcher(unido).replaceAll(" ").strip();
	}

	/**
	 * Valida un nombre o apellido tal como quedará después de limpiarlo.
	 *
	 * @param obligatorio si el campo no puede quedar vacío
	 * @return el mensaje para la persona si se rechaza, o vacío si es válido
	 */
	public Optional<String> validarNombre(String texto, boolean obligatorio) {
		String limpio = limpiar(texto);
		if (limpio.isEmpty()) {
			return obligatorio ? Optional.of(MENSAJE_OBLIGATORIO) : Optional.empty();
		}
		if (limpio.codePointCount(0, limpio.length()) > MAXIMO_CARACTERES) {
			return Optional.of(MENSAJE_LARGO);
		}
		// Además de usar solo caracteres permitidos, debe haber al menos una letra: "-" no es un nombre
		if (!CARACTERES_PERMITIDOS.matcher(limpio).matches() || limpio.codePoints().noneMatch(Character::isLetter)) {
			return Optional.of(MENSAJE_CARACTERES);
		}
		return Optional.empty();
	}

}
