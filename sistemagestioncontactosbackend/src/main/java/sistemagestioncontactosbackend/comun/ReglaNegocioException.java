package sistemagestioncontactosbackend.comun;

import java.util.List;

/**
 * Los datos incumplen una o varias reglas de negocio. Lleva cada error con su campo, para poder mostrarlo
 * junto a él (RF-09). Los mensajes no incluyen datos personales (RNF-02).
 */
public class ReglaNegocioException extends RuntimeException {

	/** El campo usa el nombre del formulario, por ejemplo "dni" o "telefonos[1].numero". */
	public record ErrorDeCampo(String campo, String mensaje) {
	}

	private final transient List<ErrorDeCampo> errores;

	public ReglaNegocioException(List<ErrorDeCampo> errores) {//recibe una lista de errores y realiza una copia 
		super("Los datos incumplen las reglas de negocio");
		this.errores = List.copyOf(errores);
	}

	public List<ErrorDeCampo> getErrores() {
		return errores;
	}

}
