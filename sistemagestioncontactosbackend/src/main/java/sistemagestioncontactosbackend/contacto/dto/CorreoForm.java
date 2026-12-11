package sistemagestioncontactosbackend.contacto.dto;

/** Una fila de correo del formulario. */
public class CorreoForm {

	private String correo;

	public CorreoForm() {
	}

	public CorreoForm(String correo) {
		this.correo = correo;
	}

	public String getCorreo() {
		return correo;
	}

	public void setCorreo(String correo) {
		this.correo = correo;
	}

}
