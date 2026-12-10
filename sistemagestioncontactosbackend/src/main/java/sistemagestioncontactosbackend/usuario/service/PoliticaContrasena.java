package sistemagestioncontactosbackend.usuario.service;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.springframework.stereotype.Component;

/** Reglas que debe cumplir una contraseña antes de cifrarla (RF-07). */
@Component
public class PoliticaContrasena {

	private static final int MINIMO_CARACTERES = 8;

	private static final int MAXIMO_CARACTERES = 64;

	/** BCrypt solo usa los primeros 72 bytes: lo que pase de ahí no se puede aceptar. */
	private static final int MAXIMO_BYTES = 72;

	private static final String MENSAJE_REGLA =
			"La contraseña debe tener entre 8 y 64 caracteres, con al menos una letra y un número";

	private static final String MENSAJE_DEMASIADO_LARGA = "La contraseña es demasiado larga";

	/**
	 * Comprueba la contraseña sin modificarla ni recortarla.
	 *
	 * @return el mensaje para la persona si se rechaza, o vacío si es válida
	 */
	public Optional<String> validar(String contrasena) {
		if (contrasena == null || !cumpleLaRegla(contrasena)) {//si la contraseña es null y no cumple la regla 
		                                                       //de 8 caracteres y una letra y numeros 
			return Optional.of(MENSAJE_REGLA);//devuelve el mensaje con lo que deberia tener la contrasena
		}
		if (contrasena.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) {
			return Optional.of(MENSAJE_DEMASIADO_LARGA);//si la contraseña  el maximo de byte es masde 72 es muy larga 
		}
		return Optional.empty();
	}

	private boolean cumpleLaRegla(String contrasena) {//si cumple esto sale TRUE
		// Se cuentan caracteres de la contraseña que ingresa el usuario con la función codePointCount que es una función en String 
		int caracteres = contrasena.codePointCount(0, contrasena.length());
		return caracteres >= MINIMO_CARACTERES
				&& caracteres <= MAXIMO_CARACTERES
				&& contrasena.codePoints().anyMatch(Character::isLetter)//codePoint obtiene los caracteres y mira si hay una letra 
				&& contrasena.codePoints().anyMatch(Character::isDigit);////codePoint obtiene los caracteres y mira si hay un numero 
	}

}
