package pruebasesquema;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Entidad solo de pruebas que no coincide con su tabla: usuario no tiene la columna apodo. */
@Entity
@Table(name = "usuario")
public class UsuarioConColumnaInexistente {

	@Id
	private Long id;

	private String apodo;

}
