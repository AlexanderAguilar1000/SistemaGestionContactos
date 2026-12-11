package sistemagestioncontactosbackend.contacto.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Correo de un contacto, en minúsculas (tabla correo_contacto). */
@Entity
@Table(name = "correo_contacto")
public class CorreoContacto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "contacto_id", nullable = false)
	private Contacto contacto;

	@Column(nullable = false, length = 254)
	private String correo;

	/** Solo para JPA. */
	protected CorreoContacto() {
	}

	/** Se crea con Contacto.agregarCorreo. */
	CorreoContacto(Contacto contacto, String correo) {
		this.contacto = contacto;
		this.correo = correo;
	}

	public String getCorreo() {
		return correo;
	}

}
