package pruebasesquema;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Entidad solo de pruebas que coincide con la tabla usuario.
 * Está fuera del paquete base para que la aplicación no la detecte sola:
 * cada prueba la registra cuando la necesita.
 */
@Entity
@Table(name = "usuario")
public class UsuarioQueCoincide {

	@Id
	private Long id;

	private String correo;

}
