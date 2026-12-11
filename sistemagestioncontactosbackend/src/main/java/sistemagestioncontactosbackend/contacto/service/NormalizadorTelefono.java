package sistemagestioncontactosbackend.contacto.service;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/** Valida un teléfono peruano y lo deja en la forma en que se guarda: 9 dígitos (RF-12). */
@Component
public class NormalizadorTelefono {

	/** Espacios (también los de Unicode) y guiones: se pueden escribir y no forman parte del número. */
	private static final Pattern SEPARADORES = Pattern.compile("(?U)[\\s\\-]+");

	/** Código de área entre paréntesis, al principio o después del prefijo del país: (01), (044), 51(1). */
	private static final Pattern AREA_ENTRE_PARENTESIS = Pattern.compile("^(\\+?51)?\\((0?[1-9][0-9]?)\\)");

	/** Prefijo opcional del Perú. Ningún número nacional empieza en 5, así que no hay confusión. */
	private static final Pattern CON_PREFIJO = Pattern.compile("\\+?51([0-9]+)");

	/** Móvil (9 y 8 dígitos) o fijo con su código de área (0 y 8 dígitos). Igual que el CHECK de la tabla. */
	private static final Pattern NACIONAL = Pattern.compile("9[0-9]{8}|0[1-9][0-9]{7}");

	/** Fijo escrito después del prefijo del país: el código de área va sin el 0. */
	private static final Pattern FIJO_SIN_CERO = Pattern.compile("[1-9][0-9]{7}");

	/**
	 * @return el número en forma nacional de 9 dígitos, o vacío si no es un teléfono válido
	 */
	public Optional<String> normalizar(String texto) {
		if (texto == null) {
			return Optional.empty();
		}
		String numero = SEPARADORES.matcher(texto).replaceAll("");
		numero = AREA_ENTRE_PARENTESIS.matcher(numero).replaceFirst("$1$2");

		Matcher conPrefijo = CON_PREFIJO.matcher(numero);
		if (conPrefijo.matches()) {
			return sinPrefijo(conPrefijo.group(1));
		}
		// Aquí también caen las letras, otros símbolos y otros prefijos: no coinciden con el patrón
		return NACIONAL.matcher(numero).matches() ? Optional.of(numero) : Optional.empty();
	}

	/**
	 * Da formato a un número ya normalizado, para mostrarlo: "987 654 321", "(01) 456-7890" o
	 * "(044) 123-456".
	 *
	 * @param numero 9 dígitos, tal como se guarda
	 */
	public String formatear(String numero) {
		if (numero.startsWith("9")) {
			return numero.substring(0, 3) + " " + numero.substring(3, 6) + " " + numero.substring(6);
		}
		// Fijo: el código de área de Lima es 01 y los de provincias tienen un dígito más
		int area = numero.startsWith("01") ? 2 : 3;
		int guion = area + (numero.length() - area) / 2;
		return "(" + numero.substring(0, area) + ") " + numero.substring(area, guion) + "-" + numero.substring(guion);
	}

	/** Convierte a la forma nacional lo que venía después de +51 o 51. */
	private Optional<String> sinPrefijo(String resto) {
		// Un móvil tiene 9 dígitos y ya está completo
		if (resto.length() == 9 && resto.startsWith("9")) {
			return Optional.of(resto);
		}
		// Un fijo tiene 8 dígitos y le falta el 0 del código de área
		if (FIJO_SIN_CERO.matcher(resto).matches()) {
			return Optional.of("0" + resto);
		}
		return Optional.empty();
	}

}
