package sistemagestioncontactosbackend.comun;

/** Lo que se pidió no existe. El mensaje se muestra a la persona, así que no lleva detalles técnicos. */
public class RecursoNoEncontradoException extends RuntimeException {

	public RecursoNoEncontradoException(String mensaje) {
		super(mensaje);
	}

}
