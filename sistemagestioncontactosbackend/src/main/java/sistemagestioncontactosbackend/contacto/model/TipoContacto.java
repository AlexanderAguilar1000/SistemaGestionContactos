package sistemagestioncontactosbackend.contacto.model;

import java.util.Arrays;
import java.util.Optional;

/** Qué es un contacto para la empresa (RF-19). Se guarda como texto en la columna tipo_contacto. */
public enum TipoContacto {

	CLIENTE("Cliente"), PROVEEDOR("Proveedor"), AMBOS("Ambos");

	private final String etiqueta;

	TipoContacto(String etiqueta) {
		this.etiqueta = etiqueta;
	}

	/** El texto que se muestra en pantalla. */
	public String etiqueta() {
		return etiqueta;
	}

	/**
	 * El tipo que corresponde a un texto recibido de un formulario. Vacío si es null, está en blanco o no es
	 * exactamente uno de los tres nombres.
	 */
	public static Optional<TipoContacto> desde(String texto) {
		if (texto == null) {
			return Optional.empty();
		}
		return Arrays.stream(values()).filter(tipo -> tipo.name().equals(texto)).findFirst();
	}

}
