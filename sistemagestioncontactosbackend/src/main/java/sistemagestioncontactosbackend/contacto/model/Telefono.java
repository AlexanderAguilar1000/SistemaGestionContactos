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

/** Teléfono de un contacto, en forma nacional de 9 dígitos (tabla telefono). */
@Entity
@Table(name = "telefono")
public class Telefono {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "contacto_id", nullable = false)
	private Contacto contacto;

	@Column(nullable = false, length = 9)
	private String numero;

	/** Solo para JPA. */
	protected Telefono() {
	}

	/** Se crea con Contacto.agregarTelefono. */
	Telefono(Contacto contacto, String numero) {
		this.contacto = contacto;
		this.numero = numero;
	}

	public String getNumero() {
		return numero;
	}

}
