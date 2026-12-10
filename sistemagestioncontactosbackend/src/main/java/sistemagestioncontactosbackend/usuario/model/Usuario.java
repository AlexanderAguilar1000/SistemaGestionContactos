package sistemagestioncontactosbackend.usuario.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Persona que puede entrar al sistema (tabla usuario). */
@Entity
@Table(name = "usuario")
public class Usuario {

	public static final int MAXIMO_NOMBRE = 100;

	public static final int MAXIMO_CORREO = 254;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = MAXIMO_NOMBRE)
	private String nombre;

	/** Siempre en minúsculas. */
	@Column(nullable = false, length = MAXIMO_CORREO, unique = true)
	private String correo;

	/** Hash BCrypt: la contraseña nunca se guarda. */
	@Column(nullable = false, length = 60)
	private String contrasenaHash;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Rol rol;

	@Column(nullable = false)
	private boolean activo = true;

	@Column(nullable = false)
	private int intentosFallidos;

	private Instant bloqueadoHasta;

	@Column(nullable = false, updatable = false)
	private Instant creadoEn;

	/** Solo para JPA. */
	protected Usuario() {
	}

	/** Un usuario nuevo nace activo, sin intentos fallidos ni bloqueo. */
	public Usuario(String nombre, String correo, String contrasenaHash, Rol rol) {
		this.nombre = nombre;
		this.correo = correo;
		this.contrasenaHash = contrasenaHash;
		this.rol = rol;
		this.creadoEn = Instant.now();
	}

	public Long getId() {
		return id;
	}

	public String getNombre() {
		return nombre;
	}

	public String getCorreo() {
		return correo;
	}

	public String getContrasenaHash() {
		return contrasenaHash;
	}

	public Rol getRol() {
		return rol;
	}

	public boolean isActivo() {
		return activo;
	}

}
