package sistemagestioncontactosbackend.contacto.dto;

import java.util.ArrayList;
import java.util.List;

import org.springframework.web.multipart.MultipartFile;

/** Datos del formulario de un contacto, tal como se escribieron. Las reglas las aplica ContactoService. */
public class ContactoForm {

	/** Filas que ofrece el formulario nuevo: tantas como el máximo de teléfonos y de correos (RF-09). */
	private static final int FILAS = 5;

	private String primerNombre;

	private String segundoNombre;

	private String apellidoPaterno;

	private String apellidoMaterno;

	private String dni;

	/** Nombre del tipo elegido (CLIENTE, PROVEEDOR o AMBOS), tal como llegó. Null: nada elegido (RF-19). */
	private String tipo;

	private MultipartFile foto;

	private List<TelefonoForm> telefonos = new ArrayList<>();

	private List<CorreoForm> correos = new ArrayList<>();

	/** Un formulario sin datos, con todas las filas de teléfono y de correo vacías. */
	public static ContactoForm vacio() {
		ContactoForm formulario = new ContactoForm();
		for (int fila = 0; fila < FILAS; fila++) {
			formulario.telefonos.add(new TelefonoForm());
			formulario.correos.add(new CorreoForm());
		}
		return formulario;
	}

	public String getPrimerNombre() {
		return primerNombre;
	}

	public void setPrimerNombre(String primerNombre) {
		this.primerNombre = primerNombre;
	}

	public String getSegundoNombre() {
		return segundoNombre;
	}

	public void setSegundoNombre(String segundoNombre) {
		this.segundoNombre = segundoNombre;
	}

	public String getApellidoPaterno() {
		return apellidoPaterno;
	}

	public void setApellidoPaterno(String apellidoPaterno) {
		this.apellidoPaterno = apellidoPaterno;
	}

	public String getApellidoMaterno() {
		return apellidoMaterno;
	}

	public void setApellidoMaterno(String apellidoMaterno) {
		this.apellidoMaterno = apellidoMaterno;
	}

	public String getDni() {
		return dni;
	}

	public void setDni(String dni) {
		this.dni = dni;
	}

	public String getTipo() {
		return tipo;
	}

	public void setTipo(String tipo) {
		this.tipo = tipo;
	}

	/** La foto elegida al registrar (RF-14). Es opcional y no se conserva si el formulario vuelve con errores. */
	public MultipartFile getFoto() {
		return foto;
	}

	public void setFoto(MultipartFile foto) {
		this.foto = foto;
	}

	public List<TelefonoForm> getTelefonos() {
		return telefonos;
	}

	public void setTelefonos(List<TelefonoForm> telefonos) {
		this.telefonos = telefonos;
	}

	public List<CorreoForm> getCorreos() {
		return correos;
	}

	public void setCorreos(List<CorreoForm> correos) {
		this.correos = correos;
	}

}
