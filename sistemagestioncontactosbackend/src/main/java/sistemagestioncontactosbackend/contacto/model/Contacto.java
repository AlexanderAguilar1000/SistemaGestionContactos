package sistemagestioncontactosbackend.contacto.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Cliente o proveedor de la empresa (tabla contacto). */
@Entity
@Table(name = "contacto")
public class Contacto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 50)
	private String primerNombre;

	@Column(length = 50)
	private String segundoNombre;

	@Column(nullable = false, length = 50)
	private String apellidoPaterno;

	@Column(length = 50)
	private String apellidoMaterno;

	@Column(nullable = false, length = 8, unique = true)
	private String dni;

	/** Cliente, proveedor o ambos (RF-19). Se guarda como texto, no como número de orden. */
	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_contacto", nullable = false, length = 10)
	private TipoContacto tipoContacto;

	/** Nombres y apellidos en minúsculas y sin tildes, para buscar (RF-15). */
	@Column(nullable = false, length = 210)
	private String textoBusqueda;

	/** Detecta que otra persona guardó cambios mientras se editaba (RF-17). */
	@Version
	private long version;

	@Column(nullable = false, updatable = false)
	private Instant creadoEn;

	@Column(nullable = false)
	private Instant actualizadoEn;

	@OneToMany(mappedBy = "contacto", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<Telefono> telefonos = new ArrayList<>();

	@OneToMany(mappedBy = "contacto", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<CorreoContacto> correos = new ArrayList<>();

	/** Solo para JPA. */
	protected Contacto() {
	}

	/** Los datos deben llegar ya validados y normalizados. Los opcionales sin contenido son null. */
	public Contacto(String primerNombre, String segundoNombre, String apellidoPaterno, String apellidoMaterno,
			String dni, TipoContacto tipoContacto, String textoBusqueda) {
		this.primerNombre = primerNombre;
		this.segundoNombre = segundoNombre;
		this.apellidoPaterno = apellidoPaterno;
		this.apellidoMaterno = apellidoMaterno;
		this.dni = dni;
		this.tipoContacto = tipoContacto;
		this.textoBusqueda = textoBusqueda;
		this.creadoEn = Instant.now();
		this.actualizadoEn = this.creadoEn;
	}

	/** Cambia los datos propios (RF-17, RF-19). Deben llegar ya validados y normalizados, como en el constructor. */
	public void actualizarDatos(String primerNombre, String segundoNombre, String apellidoPaterno,
			String apellidoMaterno, String dni, TipoContacto tipoContacto, String textoBusqueda) {
		this.primerNombre = primerNombre;
		this.segundoNombre = segundoNombre;
		this.apellidoPaterno = apellidoPaterno;
		this.apellidoMaterno = apellidoMaterno;
		this.dni = dni;
		this.tipoContacto = tipoContacto;
		this.textoBusqueda = textoBusqueda;
		this.actualizadoEn = Instant.now();
	}

	public void agregarTelefono(String numero) {
		telefonos.add(new Telefono(this, numero));
	}

	public void agregarCorreo(String correo) {
		correos.add(new CorreoContacto(this, correo));
	}

	/**
	 * Deja exactamente estos teléfonos (RF-17): quita los que ya no están y añade los nuevos. Los que se
	 * mantienen no se tocan, para no borrar y volver a insertar el mismo número (UNIQUE por contacto).
	 */
	public void reemplazarTelefonos(Collection<String> numeros) {
		telefonos.removeIf(telefono -> !numeros.contains(telefono.getNumero()));
		Set<String> actuales = telefonos.stream().map(Telefono::getNumero).collect(Collectors.toSet());
		numeros.stream().filter(numero -> !actuales.contains(numero)).forEach(this::agregarTelefono);
	}

	/** Igual que {@link #reemplazarTelefonos} para los correos. */
	public void reemplazarCorreos(Collection<String> direcciones) {
		correos.removeIf(correo -> !direcciones.contains(correo.getCorreo()));
		Set<String> actuales = correos.stream().map(CorreoContacto::getCorreo).collect(Collectors.toSet());
		direcciones.stream().filter(direccion -> !actuales.contains(direccion)).forEach(this::agregarCorreo);
	}

	public Long getId() {
		return id;
	}

	public String getPrimerNombre() {
		return primerNombre;
	}

	public String getSegundoNombre() {
		return segundoNombre;
	}

	public String getApellidoPaterno() {
		return apellidoPaterno;
	}

	public String getApellidoMaterno() {
		return apellidoMaterno;
	}

	public String getDni() {
		return dni;
	}

	public TipoContacto getTipoContacto() {
		return tipoContacto;
	}

	public String getTextoBusqueda() {
		return textoBusqueda;
	}

	public List<Telefono> getTelefonos() {
		return Collections.unmodifiableList(telefonos);
	}

	public List<CorreoContacto> getCorreos() {
		return Collections.unmodifiableList(correos);
	}

}
