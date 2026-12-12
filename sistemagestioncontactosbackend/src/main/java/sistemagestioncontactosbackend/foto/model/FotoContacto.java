package sistemagestioncontactosbackend.foto.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import sistemagestioncontactosbackend.contacto.model.Contacto;

/**
 * Foto de un contacto (tabla foto_contacto). Máximo una por contacto: su clave es la del contacto
 * (@MapsId). Se guarda en una tabla aparte para que la lista y el detalle no carguen los bytes. No guarda el
 * nombre original del archivo (RF-14).
 */
@Entity
@Table(name = "foto_contacto")
public class FotoContacto {

	@Id
	private Long contactoId;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "contacto_id")
	private Contacto contacto;

	/** image/jpeg o image/png. */
	@Column(nullable = false, length = 10)
	private String tipo;

	/** La imagen, como byte[] y sin @Lob: un objeto grande de PostgreSQL no se borra en cascada. */
	@Column(nullable = false)
	private byte[] datos;

	@Column(nullable = false)
	private int tamanoBytes;

	@Column(nullable = false)
	private Instant actualizadoEn;

	/** Solo para JPA. */
	protected FotoContacto() {
	}

	public FotoContacto(Contacto contacto, String tipo, byte[] datos) {
		this.contacto = contacto;
		this.tipo = tipo;
		this.datos = datos;
		this.tamanoBytes = datos.length;
		this.actualizadoEn = Instant.now();
	}

	public Long getContactoId() {
		return contactoId;
	}

	public String getTipo() {
		return tipo;
	}

	public byte[] getDatos() {
		return datos;
	}

	public int getTamanoBytes() {
		return tamanoBytes;
	}

	public Instant getActualizadoEn() {
		return actualizadoEn;
	}

}
