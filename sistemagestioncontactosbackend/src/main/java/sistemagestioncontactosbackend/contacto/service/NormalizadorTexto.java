package sistemagestioncontactosbackend.contacto.service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/** Limpia y valida los nombres y apellidos de un contacto (RF-10) y genera su texto de búsqueda (RF-15). */
@Component
public class NormalizadorTexto {

	private static final int MAXIMO_CARACTERES = 50;

	/** Uno o más espacios seguidos. (?U) incluye los de Unicode, como el espacio de no separación. */
	private static final Pattern ESPACIOS = Pattern.compile("(?U)\\s+");

	/** Letras del alfabeto latino, espacio, apóstrofe (recto o curvo) y guion. */
	private static final Pattern CARACTERES_PERMITIDOS = Pattern.compile("[[\\p{IsLatin}&&\\p{L}] '’\\-]+");

	/** Marcas que acompañan a una letra: tildes, diéresis y la virgulilla de la ñ. */
	private static final Pattern MARCAS = Pattern.compile("\\p{M}+");

	private static final String MENSAJE_OBLIGATORIO = "Este campo es obligatorio";

	private static final String MENSAJE_LARGO = "Máximo 50 caracteres";

	private static final String MENSAJE_CARACTERES = "Solo se permiten letras, espacios, apóstrofes y guiones";

	/**
	 * Deja el texto como se debe guardar: con la tilde unida a su letra (forma NFC), sin espacios en los
	 * extremos y con un solo espacio entre palabras.
	 *
	 * @return el texto limpio, o una cadena vacía si no había contenido
	 */
	//QUITA ESPACIOS del texto que envia el usuario
	public String limpiar(String texto) {
		if (texto == null) {
			return "";
		}
		String unido = Normalizer.normalize(texto, Normalizer.Form.NFC);//lo que hace si el caracter tiene una tilde lo junta con su vocal que la lleva
		// Primero se convierten todos los espacios en el normal, y así strip() quita los de los extremos
		return ESPACIOS.matcher(unido).replaceAll(" ").strip();//remplaza un grupo de espacio por un espacio  ejemplo  " Juan Carlos " resultado final "Juan Carlos"
	}

	/**
	 * Prepara un texto para compararlo al buscar: en minúsculas y sin tildes (RF-15). Sirve tanto para los
	 * nombres y apellidos que se guardan como para el término que se escribe al buscar.
	 *
	 * @param partes uno o varios textos; los vacíos o nulos se omiten
	 * @return las partes limpias separadas por un espacio, o una cadena vacía si no había contenido
	 */
	//Permite realizar la busqueda correctamente arreglado lo que digita el usuario para que realice la busqueda
	public String textoDeBusqueda(String... partes) {//permite pasar uno o varios textos 
		if (partes == null) {
			return "";
		}
		String junto = Arrays.stream(partes)
				.map(this::limpiar)
				.filter(parte -> !parte.isEmpty())
				.collect(Collectors.joining(" "));//Ejemplo: "José", null, " Pérez ", "" → "José Pérez".
		// La forma NFD separa cada letra de sus marcas ("é" pasa a "e" más el acento) y así se pueden quitar
		String separado = Normalizer.normalize(junto, Normalizer.Form.NFD);
		return MARCAS.matcher(separado).replaceAll("").toLowerCase(Locale.ROOT);//pasa todo a minusculas 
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
