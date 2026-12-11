package sistemagestioncontactosbackend.contacto.dto;

/** Una fila de teléfono del formulario. */
public class TelefonoForm {

	private String numero;

	public TelefonoForm() {
	}

	public TelefonoForm(String numero) {
		this.numero = numero;
	}

	public String getNumero() {
		return numero;
	}

	public void setNumero(String numero) {
		this.numero = numero;
	}

}
